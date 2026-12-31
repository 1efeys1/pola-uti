package com.polauti.app.ui.project

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.polauti.app.PolaUtiApp
import com.polauti.app.data.ProjectEntity
import com.polauti.app.engine.BitmapCodec
import com.polauti.app.engine.InkMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PatternViewMode { LINE, BLEND, PHOTO }
enum class CanvasTool { MOVE, ERASE }

enum class EraserBrushSize(val label: String, val screenDiameterDp: Float) {
    SMALL("Kecil", 22f),
    MEDIUM("Sedang", 38f),
    LARGE("Besar", 58f),
}

data class ProjectUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val project: ProjectEntity? = null,
    val originalBitmap: Bitmap? = null,
    val compositedLineBitmap: Bitmap? = null,
    val transparentInkBitmap: Bitmap? = null,
    val lineRevision: Int = 0,
    val pxPerCm: Float = 60f,
    val viewMode: PatternViewMode = PatternViewMode.LINE,
    val isRefineOpen: Boolean = false,
    val canvasTool: CanvasTool = CanvasTool.MOVE,
    val brushSize: EraserBrushSize = EraserBrushSize.MEDIUM,
    val showRotateBar: Boolean = false,
    val isLocked: Boolean = false,
    val showRenameDialog: Boolean = false,
    val canUndo: Boolean = false,
)

class ProjectViewModel(
    application: Application,
    private val projectId: Long,
) : AndroidViewModel(application) {

    private val app = application as PolaUtiApp
    private val dao = app.database.projectDao()
    private val fileStore = app.fileStore
    private val rulerStore = app.rulerStore
    private val converter = app.patternConverter

    private val _uiState = MutableStateFlow(ProjectUiState(pxPerCm = rulerStore.pxPerCm.value))
    val uiState: StateFlow<ProjectUiState> = _uiState.asStateFlow()

    private var cachedInkMap: InkMap? = null
    private var rawRenderedLines: Bitmap? = null
    private var eraserMask: Bitmap? = null
    private var eraserCanvas: Canvas? = null
    private val undoSnapshots = ArrayDeque<Bitmap>()

    private var activeStrokeBackup: Bitmap? = null
    private var lastEraseBitmapPt: Point2D? = null

    private var dirtyLinePreview = false
    private var dirtyEraserMask = false
    private var eraserCleared = false
    private var saveJob: Job? = null
    private var thicknessJob: Job? = null

    private val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotErasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    init {
        viewModelScope.launch {
            rulerStore.pxPerCm.collect { px ->
                _uiState.update { it.copy(pxPerCm = px) }
            }
        }
        loadProject()
    }

    private fun loadProject() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val entity = dao.getById(projectId) ?: return@withContext null
                val orig = fileStore.loadOriginalCrop(projectId)
                val ink = fileStore.loadInkMap(projectId)
                val maskLoaded = fileStore.loadEraserMask(projectId)
                val rawLines = if (ink != null) {
                    BitmapCodec.rawImageToBitmap(converter.renderLines(ink, entity.thickness))
                } else {
                    fileStore.loadLinePreview(projectId)
                }
                val maskW = rawLines?.width ?: orig?.width ?: 512
                val maskH = rawLines?.height ?: orig?.height ?: 512
                val mask = if (maskLoaded != null && maskLoaded.width == maskW && maskLoaded.height == maskH) {
                    maskLoaded
                } else {
                    Bitmap.createBitmap(maskW, maskH, Bitmap.Config.ARGB_8888)
                }
                val composited = if (rawLines != null) {
                    BitmapCodec.compositeLineWithEraser(rawLines, mask)
                } else {
                    null
                }
                val transparent = composited?.let { BitmapCodec.toTransparentInkBitmap(it) }
                LoadedBundle(entity, orig, ink, rawLines, mask, composited, transparent)
            }

            if (loaded == null) {
                _uiState.update { it.copy(isLoading = false, notFound = true) }
                return@launch
            }

            cachedInkMap = loaded.inkMap
            rawRenderedLines = loaded.rawLines
            eraserMask = loaded.mask
            eraserCanvas = Canvas(loaded.mask)

            _uiState.update {
                it.copy(
                    isLoading = false,
                    notFound = false,
                    project = loaded.entity,
                    originalBitmap = loaded.original,
                    compositedLineBitmap = loaded.composited,
                    transparentInkBitmap = loaded.transparent,
                    lineRevision = it.lineRevision + 1,
                )
            }
        }
    }

    private data class LoadedBundle(
        val entity: ProjectEntity,
        val original: Bitmap?,
        val inkMap: InkMap?,
        val rawLines: Bitmap?,
        val mask: Bitmap,
        val composited: Bitmap?,
        val transparent: Bitmap?,
    )

    fun setViewMode(mode: PatternViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun toggleRefineSidebar(forceOpen: Boolean? = null) {
        _uiState.update { state ->
            val nextOpen = forceOpen ?: !state.isRefineOpen
            state.copy(
                isRefineOpen = nextOpen,
                viewMode = if (nextOpen && state.viewMode == PatternViewMode.PHOTO) {
                    PatternViewMode.LINE
                } else {
                    state.viewMode
                },
                canvasTool = if (nextOpen) CanvasTool.ERASE else CanvasTool.MOVE,
                showRotateBar = if (nextOpen) false else state.showRotateBar,
            )
        }
    }

    fun finishRefine() {
        toggleRefineSidebar(false)
        flushSave()
    }

    fun setCanvasTool(tool: CanvasTool) {
        _uiState.update { it.copy(canvasTool = tool) }
    }

    fun setBrushSize(size: EraserBrushSize) {
        _uiState.update { it.copy(brushSize = size) }
    }

    fun toggleRotateBar() {
        _uiState.update {
            it.copy(
                showRotateBar = !it.showRotateBar,
                isRefineOpen = if (!it.showRotateBar) false else it.isRefineOpen,
            )
        }
    }

    fun enterLockMode() {
        flushSave()
        _uiState.update {
            it.copy(
                isLocked = true,
                isRefineOpen = false,
                showRotateBar = false,
                canvasTool = CanvasTool.MOVE,
            )
        }
    }

    fun exitLockMode() {
        _uiState.update { it.copy(isLocked = false) }
    }

    fun openRenameDialog() {
        _uiState.update { it.copy(showRenameDialog = true) }
    }

    fun closeRenameDialog() {
        _uiState.update { it.copy(showRenameDialog = false) }
    }

    fun rename(newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) {
            closeRenameDialog()
            return
        }
        updateProject(immediate = true) { it.copy(title = clean) }
        closeRenameDialog()
    }

    fun toggleFavorite() {
        updateProject(immediate = true) { it.copy(isFavorite = !it.isFavorite) }
    }

    fun toggleDone() {
        updateProject(immediate = true) { it.copy(isDone = !it.isDone) }
    }

    fun toggleMirror() {
        updateProject { it.copy(isMirrored = !it.isMirrored) }
    }

    fun setWidthCm(widthCm: Float) {
        val clamped = widthCm.coerceIn(2.0f, 30.0f)
        updateProject { it.copy(widthCm = clamped) }
    }

    fun stepWidthCm(delta: Float) {
        val current = _uiState.value.project?.widthCm ?: return
        val rounded = kotlin.math.round((current + delta) * 10f) / 10f
        setWidthCm(rounded)
    }

    fun setRotationDeg(deg: Float) {
        val wrapped = wrapAngle180(deg)
        updateProject { it.copy(rotationDeg = wrapped) }
    }

    fun stepRotationDeg(delta: Float) {
        val current = _uiState.value.project?.rotationDeg ?: return
        setRotationDeg(current + delta)
    }

    fun setBlendOpacity(opacity: Float) {
        updateProject { it.copy(blendOpacity = opacity.coerceIn(0.15f, 0.80f)) }
    }

    fun applyPan(dx: Float, dy: Float) {
        updateProject { it.copy(panX = it.panX + dx, panY = it.panY + dy) }
    }

    fun applyPanAndZoom(dx: Float, dy: Float, zoomFactor: Float) {
        updateProject { p ->
            val nextW = (p.widthCm * zoomFactor).coerceIn(2.0f, 30.0f)
            p.copy(
                panX = p.panX + dx,
                panY = p.panY + dy,
                widthCm = nextW,
            )
        }
    }

    fun recenter() {
        updateProject(immediate = true) { it.copy(panX = 0f, panY = 0f) }
    }

    fun updateThickness(level: Int) {
        val clamped = level.coerceIn(1, 5)
        val project = _uiState.value.project ?: return
        if (project.thickness == clamped) return
        updateProject { it.copy(thickness = clamped) }

        val ink = cachedInkMap ?: return
        thicknessJob?.cancel()
        thicknessJob = viewModelScope.launch {
            val rendered = withContext(Dispatchers.Default) {
                BitmapCodec.rawImageToBitmap(converter.renderLines(ink, clamped))
            }
            rawRenderedLines = rendered
            dirtyLinePreview = true
            rebuildCompositedLines()
            scheduleSave()
        }
    }

    fun beginEraseStroke(bitmapPt: Point2D, brushRadiusBitmapPx: Float) {
        val mask = eraserMask ?: return
        val canvas = eraserCanvas ?: return
        activeStrokeBackup = mask.copy(Bitmap.Config.ARGB_8888, true)
        dotErasePaint.color = Color.WHITE
        canvas.drawCircle(bitmapPt.x, bitmapPt.y, brushRadiusBitmapPx.coerceAtLeast(1.5f), dotErasePaint)
        lastEraseBitmapPt = bitmapPt
        rebuildCompositedLines()
    }

    fun continueEraseStroke(bitmapPt: Point2D, brushRadiusBitmapPx: Float) {
        val canvas = eraserCanvas ?: return
        val prev = lastEraseBitmapPt ?: bitmapPt
        erasePaint.strokeWidth = (brushRadiusBitmapPx * 2f).coerceAtLeast(3f)
        canvas.drawLine(prev.x, prev.y, bitmapPt.x, bitmapPt.y, erasePaint)
        lastEraseBitmapPt = bitmapPt
        rebuildCompositedLines()
    }

    fun endEraseStroke() {
        val backup = activeStrokeBackup
        if (backup != null) {
            undoSnapshots.addLast(backup)
            while (undoSnapshots.size > MAX_UNDO_STEPS) {
                undoSnapshots.removeFirst().recycle()
            }
            activeStrokeBackup = null
            lastEraseBitmapPt = null
            dirtyEraserMask = true
            dirtyLinePreview = true
            eraserCleared = false
            _uiState.update { it.copy(canUndo = undoSnapshots.isNotEmpty()) }
            scheduleSave()
        }
    }

    // Rolls back a partial 1-finger erase dot when a second finger turns the gesture into pinch-zoom.
    fun cancelEraseStroke() {
        val backup = activeStrokeBackup ?: return
        eraserMask = backup
        eraserCanvas = Canvas(backup)
        activeStrokeBackup = null
        lastEraseBitmapPt = null
        rebuildCompositedLines()
    }

    fun undoErase() {
        val prev = undoSnapshots.removeLastOrNull() ?: return
        eraserMask = prev
        eraserCanvas = Canvas(prev)
        dirtyEraserMask = true
        dirtyLinePreview = true
        _uiState.update { it.copy(canUndo = undoSnapshots.isNotEmpty()) }
        rebuildCompositedLines()
        scheduleSave()
    }

    fun resetRefine() {
        val mask = eraserMask ?: return
        undoSnapshots.forEach { it.recycle() }
        undoSnapshots.clear()
        val blank = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
        eraserMask = blank
        eraserCanvas = Canvas(blank)
        eraserCleared = true
        dirtyEraserMask = false
        dirtyLinePreview = true
        _uiState.update { it.copy(canUndo = false) }
        updateProject { it.copy(thickness = 3) }

        val ink = cachedInkMap
        if (ink != null) {
            viewModelScope.launch {
                rawRenderedLines = withContext(Dispatchers.Default) {
                    BitmapCodec.rawImageToBitmap(converter.renderLines(ink, 3))
                }
                rebuildCompositedLines()
                scheduleSave(immediate = true)
            }
        } else {
            rebuildCompositedLines()
            scheduleSave(immediate = true)
        }
    }

    private fun rebuildCompositedLines() {
        val raw = rawRenderedLines ?: return
        val composited = BitmapCodec.compositeLineWithEraser(raw, eraserMask)
        val transparent = BitmapCodec.toTransparentInkBitmap(composited)
        _uiState.update {
            it.copy(
                compositedLineBitmap = composited,
                transparentInkBitmap = transparent,
                lineRevision = it.lineRevision + 1,
            )
        }
    }

    private fun updateProject(
        immediate: Boolean = false,
        transform: (ProjectEntity) -> ProjectEntity,
    ) {
        val current = _uiState.value.project ?: return
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        _uiState.update { it.copy(project = updated) }
        scheduleSave(immediate)
    }

    private fun scheduleSave(immediate: Boolean = false) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            if (!immediate) delay(350L)
            persistNow()
        }
    }

    fun flushSave() {
        saveJob?.cancel()
        viewModelScope.launch { persistNow() }
    }

    private suspend fun persistNow() {
        val project = _uiState.value.project ?: return
        val saveMask = dirtyEraserMask
        val savePreview = dirtyLinePreview
        val clearMask = eraserCleared
        val maskSnapshot = if (saveMask) eraserMask?.copy(Bitmap.Config.ARGB_8888, false) else null
        val previewSnapshot = if (savePreview) _uiState.value.compositedLineBitmap?.copy(Bitmap.Config.ARGB_8888, false) else null

        dirtyEraserMask = false
        dirtyLinePreview = false
        eraserCleared = false

        withContext(Dispatchers.IO) {
            dao.update(project)
            if (clearMask) {
                fileStore.deleteEraserMask(project.id)
            } else if (maskSnapshot != null) {
                fileStore.saveEraserMask(project.id, maskSnapshot)
                maskSnapshot.recycle()
            }
            if (previewSnapshot != null) {
                fileStore.saveLinePreview(project.id, previewSnapshot)
                previewSnapshot.recycle()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        val project = _uiState.value.project ?: return
        val maskSnapshot = if (dirtyEraserMask) eraserMask?.copy(Bitmap.Config.ARGB_8888, false) else null
        val previewSnapshot = if (dirtyLinePreview) _uiState.value.compositedLineBitmap?.copy(Bitmap.Config.ARGB_8888, false) else null
        val clearMask = eraserCleared
        kotlinx.coroutines.runBlocking(Dispatchers.IO) {
            dao.update(project)
            if (clearMask) {
                fileStore.deleteEraserMask(project.id)
            } else if (maskSnapshot != null) {
                fileStore.saveEraserMask(project.id, maskSnapshot)
                maskSnapshot.recycle()
            }
            if (previewSnapshot != null) {
                fileStore.saveLinePreview(project.id, previewSnapshot)
                previewSnapshot.recycle()
            }
        }
    }

    private fun wrapAngle180(deg: Float): Float {
        var a = deg
        while (a > 180f) a -= 360f
        while (a < -180f) a += 360f
        return a
    }

    companion object {
        private const val MAX_UNDO_STEPS = 15

        fun factory(application: Application, projectId: Long): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ProjectViewModel(application, projectId) as T
                }
            }
        }
    }
}
