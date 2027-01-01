package com.polauti.app.ui.project

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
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
enum class CanvasTool { DRAW, ERASE, MOVE }

enum class PenBrushSize(val label: String, val screenDiameterDp: Float) {
    THIN("Tipis", 3.5f),
    MEDIUM("Sedang", 6.5f),
    THICK("Tebal", 11f),
}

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
    val penSize: PenBrushSize = PenBrushSize.MEDIUM,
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
    private var activePath: Path? = null
    private var activeStrokeIsDraw = false
    private var activeStrokeMoved = false
    private var lastStrokeBitmapPt: Point2D? = null

    private var dirtyLinePreview = false
    private var dirtyEraserMask = false
    private var eraserCleared = false
    private var transparentInkDirty = false
    private var saveJob: Job? = null
    private var thicknessJob: Job? = null

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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
        if (mode == PatternViewMode.BLEND && transparentInkDirty) {
            rebuildCompositedLines(includeTransparentInk = true)
        }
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
                canvasTool = if (nextOpen) CanvasTool.DRAW else CanvasTool.MOVE,
                showRotateBar = if (nextOpen) false else state.showRotateBar,
            )
        }
    }

    fun finishRefine() {
        toggleRefineSidebar(false)
        flushSave()
    }

    fun setCanvasTool(tool: CanvasTool) {
        _uiState.update { state ->
            state.copy(
                canvasTool = tool,
                viewMode = if ((tool == CanvasTool.DRAW || tool == CanvasTool.ERASE) && state.viewMode == PatternViewMode.PHOTO) {
                    PatternViewMode.LINE
                } else {
                    state.viewMode
                },
            )
        }
    }

    fun setPenSize(size: PenBrushSize) {
        _uiState.update { it.copy(penSize = size) }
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

    fun beginManualStroke(
        bitmapPt: Point2D,
        brushRadiusBitmapPx: Float,
        isDrawInk: Boolean,
    ) {
        val mask = eraserMask ?: return
        val canvas = eraserCanvas ?: return
        val strokeColor = if (isDrawInk) INK_DRAW_COLOR else Color.WHITE
        activeStrokeBackup = mask.copy(Bitmap.Config.ARGB_8888, true)
        activeStrokeIsDraw = isDrawInk
        activeStrokeMoved = false
        activePath = Path().apply { moveTo(bitmapPt.x, bitmapPt.y) }
        dotPaint.color = strokeColor
        canvas.drawCircle(bitmapPt.x, bitmapPt.y, brushRadiusBitmapPx.coerceAtLeast(1.2f), dotPaint)
        lastStrokeBitmapPt = bitmapPt
        rebuildCompositedLines(includeTransparentInk = _uiState.value.viewMode == PatternViewMode.BLEND)
    }

    fun continueManualStroke(
        bitmapPt: Point2D,
        brushRadiusBitmapPx: Float,
        isDrawInk: Boolean,
    ) {
        val backup = activeStrokeBackup ?: return
        val path = activePath ?: return
        val prev = lastStrokeBitmapPt ?: bitmapPt
        val midX = (prev.x + bitmapPt.x) * 0.5f
        val midY = (prev.y + bitmapPt.y) * 0.5f
        path.quadTo(prev.x, prev.y, midX, midY)
        activeStrokeMoved = true
        lastStrokeBitmapPt = bitmapPt

        val restored = backup.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(restored)
        val strokeColor = if (isDrawInk) INK_DRAW_COLOR else Color.WHITE
        strokePaint.color = strokeColor
        strokePaint.strokeWidth = (brushRadiusBitmapPx * 2f).coerceAtLeast(2.4f)
        canvas.drawPath(path, strokePaint)
        eraserMask?.recycle()
        eraserMask = restored
        eraserCanvas = canvas
        rebuildCompositedLines(includeTransparentInk = _uiState.value.viewMode == PatternViewMode.BLEND)
    }

    fun endManualStroke() {
        val backup = activeStrokeBackup
        if (backup != null) {
            if (activeStrokeMoved) {
                val path = activePath
                val lastPt = lastStrokeBitmapPt
                val canvas = eraserCanvas
                if (path != null && lastPt != null && canvas != null) {
                    path.lineTo(lastPt.x, lastPt.y)
                    val color = if (activeStrokeIsDraw) INK_DRAW_COLOR else Color.WHITE
                    strokePaint.color = color
                    canvas.drawPath(path, strokePaint)
                }
            }
            undoSnapshots.addLast(backup)
            while (undoSnapshots.size > MAX_UNDO_STEPS) {
                undoSnapshots.removeFirst().recycle()
            }
            activeStrokeBackup = null
            activePath = null
            activeStrokeMoved = false
            lastStrokeBitmapPt = null
            dirtyEraserMask = true
            dirtyLinePreview = true
            eraserCleared = false
            _uiState.update { it.copy(canUndo = undoSnapshots.isNotEmpty()) }
            rebuildCompositedLines(includeTransparentInk = true)
            scheduleSave()
        }
    }

    // Rolls back a partial 1-finger stroke when a second finger turns the gesture into pinch-zoom.
    fun cancelManualStroke() {
        val backup = activeStrokeBackup ?: return
        eraserMask = backup
        eraserCanvas = Canvas(backup)
        activeStrokeBackup = null
        activePath = null
        activeStrokeMoved = false
        lastStrokeBitmapPt = null
        rebuildCompositedLines(includeTransparentInk = true)
    }

    fun undoErase() {
        val prev = undoSnapshots.removeLastOrNull() ?: return
        eraserMask = prev
        eraserCanvas = Canvas(prev)
        dirtyEraserMask = true
        dirtyLinePreview = true
        _uiState.update { it.copy(canUndo = undoSnapshots.isNotEmpty()) }
        rebuildCompositedLines(includeTransparentInk = true)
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
                rebuildCompositedLines(includeTransparentInk = true)
                scheduleSave(immediate = true)
            }
        } else {
            rebuildCompositedLines(includeTransparentInk = true)
            scheduleSave(immediate = true)
        }
    }

    private fun rebuildCompositedLines(includeTransparentInk: Boolean = true) {
        val raw = rawRenderedLines ?: return
        val composited = BitmapCodec.compositeLineWithEraser(raw, eraserMask)
        val transparent = if (includeTransparentInk) {
            transparentInkDirty = false
            BitmapCodec.toTransparentInkBitmap(composited)
        } else {
            transparentInkDirty = true
            _uiState.value.transparentInkBitmap
        }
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
        private const val INK_DRAW_COLOR = 0xFF141414.toInt()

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
