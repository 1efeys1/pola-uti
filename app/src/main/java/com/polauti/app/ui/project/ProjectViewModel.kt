package com.polauti.app.ui.project

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.polauti.app.PolaUtiApp
import com.polauti.app.data.ProjectEntity
import com.polauti.app.data.StoredProjectLayers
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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.round

enum class PatternViewMode { LINE, BLEND, PHOTO }
enum class CanvasTool { DRAW, ERASE, MOVE }

enum class PenBrushPreset(val label: String, val diameterDp: Float) {
    FINE("Halus", 2.2f),
    THIN("Tipis", 4.0f),
    MEDIUM("Sedang", 7.0f),
    THICK("Tebal", 14.0f),
}

enum class EraserBrushPreset(val label: String, val diameterDp: Float) {
    SMALL("Kecil", 18f),
    MEDIUM("Sedang", 34f),
    LARGE("Besar", 56f),
}

data class ActiveManualStroke(
    val layerId: String,
    val stroke: ManualStroke,
)

data class ProjectUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val project: ProjectEntity? = null,
    val originalBitmap: Bitmap? = null,
    val transparentBaseInkBitmap: Bitmap? = null,
    val baseWidth: Int = 512,
    val baseHeight: Int = 512,
    val layers: List<DrawingLayer> = DrawingLayer.defaultLayers(),
    val activeLayerId: String = "layer_1",
    val activeStroke: ActiveManualStroke? = null,
    val lineRevision: Int = 0,
    val pxPerCm: Float = 60f,
    val viewMode: PatternViewMode = PatternViewMode.LINE,
    val isRefineOpen: Boolean = false,
    val canvasTool: CanvasTool = CanvasTool.MOVE,
    val penDiameterDp: Float = DEFAULT_PEN_DP,
    val eraserDiameterDp: Float = DEFAULT_ERASER_DP,
    val showRotateBar: Boolean = false,
    val isLocked: Boolean = false,
    val showRenameDialog: Boolean = false,
    val renameLayerTarget: DrawingLayer? = null,
    val showResetConfirmDialog: Boolean = false,
    val canUndo: Boolean = false,
) {
    val activeLayer: DrawingLayer?
        get() = layers.firstOrNull { it.id == activeLayerId } ?: layers.lastOrNull()

    companion object {
        const val MIN_PEN_DP = 1.5f
        const val MAX_PEN_DP = 24.0f
        const val DEFAULT_PEN_DP = 5.5f
        const val MIN_ERASER_DP = 10.0f
        const val MAX_ERASER_DP = 72.0f
        const val DEFAULT_ERASER_DP = 34.0f
    }
}

class ProjectViewModel(
    application: Application,
    private val projectId: Long,
) : AndroidViewModel(application) {

    private val app = application as PolaUtiApp
    private val dao = app.database.projectDao()
    private val fileStore = app.fileStore
    private val layersStore = app.layersStore
    private val rulerStore = app.rulerStore
    private val converter = app.patternConverter

    private val _uiState = MutableStateFlow(ProjectUiState(pxPerCm = rulerStore.pxPerCm.value))
    val uiState: StateFlow<ProjectUiState> = _uiState.asStateFlow()

    private var cachedInkMap: InkMap? = null
    private var rawRenderedLines: Bitmap? = null
    private var legacyEraserMask: Bitmap? = null
    private var nextLayerNumber = 2

    private val undoStack = ArrayDeque<List<DrawingLayer>>()
    private val activePoints = ArrayList<Point2D>()
    private var preStrokeLayersSnapshot: List<DrawingLayer>? = null
    private var activeStrokeLayerId: String? = null
    private var activeStrokeIsDraw = false
    private var activeStrokeRadiusBasePx = 2f

    private var dirtyLayers = false
    private var deleteLegacyMaskOnSave = false
    private var saveJob: Job? = null
    private var thicknessJob: Job? = null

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
                val legacyMask = fileStore.loadEraserMask(projectId)
                val storedLayers = layersStore.load(projectId)
                val rawLines = if (ink != null) {
                    BitmapCodec.rawImageToBitmap(converter.renderLines(ink, entity.thickness))
                } else {
                    fileStore.loadLinePreview(projectId)
                }
                val baseW = rawLines?.width ?: orig?.width ?: 512
                val baseH = rawLines?.height ?: orig?.height ?: 512
                val validLegacyMask = legacyMask?.takeIf {
                    it.width == baseW && it.height == baseH
                }
                val transparentBase = rawLines?.let {
                    val baseWithLegacy = BitmapCodec.compositeLineWithEraser(it, validLegacyMask)
                    val transparent = BitmapCodec.toTransparentInkBitmap(baseWithLegacy)
                    baseWithLegacy.recycle()
                    transparent
                }

                val layers = storedLayers?.layers ?: DrawingLayer.defaultLayers()
                val activeId = storedLayers?.activeLayerId?.takeIf { id ->
                    layers.any { it.id == id }
                } ?: layers.last().id
                val nextNum = storedLayers?.nextLayerNumber ?: inferNextLayerNumber(layers)

                LoadedBundle(
                    entity = entity,
                    original = orig,
                    inkMap = ink,
                    rawLines = rawLines,
                    legacyMask = validLegacyMask,
                    transparentBase = transparentBase,
                    baseWidth = baseW,
                    baseHeight = baseH,
                    layers = layers,
                    activeLayerId = activeId,
                    nextLayerNumber = nextNum,
                )
            }

            if (loaded == null) {
                _uiState.update { it.copy(isLoading = false, notFound = true) }
                return@launch
            }

            cachedInkMap = loaded.inkMap
            rawRenderedLines = loaded.rawLines
            legacyEraserMask = loaded.legacyMask
            nextLayerNumber = loaded.nextLayerNumber

            _uiState.update {
                it.copy(
                    isLoading = false,
                    notFound = false,
                    project = loaded.entity,
                    originalBitmap = loaded.original,
                    transparentBaseInkBitmap = loaded.transparentBase,
                    baseWidth = loaded.baseWidth,
                    baseHeight = loaded.baseHeight,
                    layers = loaded.layers,
                    activeLayerId = loaded.activeLayerId,
                    lineRevision = it.lineRevision + 1,
                )
            }
        }
    }

    private fun inferNextLayerNumber(layers: List<DrawingLayer>): Int {
        val maxExisting = layers.mapNotNull { layer ->
            layer.id.removePrefix("layer_").toIntOrNull()
        }.maxOrNull() ?: 1
        return (maxExisting + 1).coerceAtLeast(2)
    }

    private data class LoadedBundle(
        val entity: ProjectEntity,
        val original: Bitmap?,
        val inkMap: InkMap?,
        val rawLines: Bitmap?,
        val legacyMask: Bitmap?,
        val transparentBase: Bitmap?,
        val baseWidth: Int,
        val baseHeight: Int,
        val layers: List<DrawingLayer>,
        val activeLayerId: String,
        val nextLayerNumber: Int,
    )

    fun setViewMode(mode: PatternViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun toggleRefineSidebar(
        forceOpen: Boolean? = null,
        selectDrawIfIdle: Boolean = true,
    ) {
        val wasOpen = _uiState.value.isRefineOpen
        val nextOpen = forceOpen ?: !wasOpen
        _uiState.update { state ->
            val nextActiveId = if (nextOpen && state.layers.none { it.id == state.activeLayerId }) {
                state.layers.lastOrNull()?.id ?: DrawingLayer.BASE_LAYER_ID
            } else {
                state.activeLayerId
            }
            val nextTool = if (nextOpen && selectDrawIfIdle && state.canvasTool == CanvasTool.MOVE) {
                CanvasTool.DRAW
            } else {
                state.canvasTool
            }
            state.copy(
                isRefineOpen = nextOpen,
                activeLayerId = nextActiveId,
                viewMode = if (nextOpen && state.viewMode == PatternViewMode.PHOTO && nextTool != CanvasTool.MOVE) {
                    PatternViewMode.LINE
                } else {
                    state.viewMode
                },
                canvasTool = nextTool,
                showRotateBar = if (nextOpen) false else state.showRotateBar,
            )
        }
        if (!nextOpen && dirtyLayers) {
            flushSave()
        }
    }

    fun finishRefine() {
        toggleRefineSidebar(forceOpen = false)
        flushSave()
    }

    fun setCanvasTool(tool: CanvasTool) {
        _uiState.update { state ->
            state.copy(
                canvasTool = tool,
                viewMode = if ((tool == CanvasTool.DRAW || tool == CanvasTool.ERASE) &&
                    state.viewMode == PatternViewMode.PHOTO
                ) {
                    PatternViewMode.LINE
                } else {
                    state.viewMode
                },
            )
        }
    }

    fun setPenDiameterDp(diameterDp: Float) {
        val clamped = diameterDp.coerceIn(ProjectUiState.MIN_PEN_DP, ProjectUiState.MAX_PEN_DP)
        _uiState.update { it.copy(penDiameterDp = clamped) }
    }

    fun setEraserDiameterDp(diameterDp: Float) {
        val clamped = diameterDp.coerceIn(ProjectUiState.MIN_ERASER_DP, ProjectUiState.MAX_ERASER_DP)
        _uiState.update { it.copy(eraserDiameterDp = clamped) }
    }

    fun selectLayer(layerId: String) {
        if (_uiState.value.layers.none { it.id == layerId }) return
        _uiState.update { it.copy(activeLayerId = layerId) }
        dirtyLayers = true
        scheduleSave()
    }

    fun addLayer() {
        val current = _uiState.value
        pushUndoSnapshot(current.layers)
        val newId = "layer_$nextLayerNumber"
        val newName = "Layer $nextLayerNumber"
        nextLayerNumber++
        val newLayer = DrawingLayer(
            id = newId,
            name = newName,
            isBase = false,
            isVisible = true,
        )
        _uiState.update {
            it.copy(
                layers = it.layers + newLayer,
                activeLayerId = newId,
                canvasTool = CanvasTool.DRAW,
                canUndo = undoStack.isNotEmpty(),
                lineRevision = it.lineRevision + 1,
            )
        }
        dirtyLayers = true
        scheduleSave()
    }

    fun toggleLayerVisibility(layerId: String) {
        _uiState.update { state ->
            val updated = state.layers.map { layer ->
                if (layer.id == layerId) layer.copy(isVisible = !layer.isVisible) else layer
            }
            state.copy(
                layers = updated,
                lineRevision = state.lineRevision + 1,
            )
        }
        dirtyLayers = true
        scheduleSave()
    }

    fun moveLayerUp(layerId: String) {
        val current = _uiState.value.layers
        val idx = current.indexOfFirst { it.id == layerId }
        if (idx <= 0 || idx >= current.lastIndex || current[idx].isBase) return
        pushUndoSnapshot(current)
        val mutable = current.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(idx + 1, item)
        _uiState.update {
            it.copy(
                layers = mutable,
                canUndo = undoStack.isNotEmpty(),
                lineRevision = it.lineRevision + 1,
            )
        }
        dirtyLayers = true
        scheduleSave()
    }

    fun moveLayerDown(layerId: String) {
        val current = _uiState.value.layers
        val idx = current.indexOfFirst { it.id == layerId }
        // Keep Layer Dasar pinned at index 0.
        if (idx <= 1 || current[idx].isBase) return
        pushUndoSnapshot(current)
        val mutable = current.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(idx - 1, item)
        _uiState.update {
            it.copy(
                layers = mutable,
                canUndo = undoStack.isNotEmpty(),
                lineRevision = it.lineRevision + 1,
            )
        }
        dirtyLayers = true
        scheduleSave()
    }

    fun openRenameLayerDialog(layerId: String) {
        val target = _uiState.value.layers.firstOrNull { it.id == layerId } ?: return
        if (target.isBase) return
        _uiState.update { it.copy(renameLayerTarget = target) }
    }

    fun closeRenameLayerDialog() {
        _uiState.update { it.copy(renameLayerTarget = null) }
    }

    fun renameLayer(layerId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) {
            closeRenameLayerDialog()
            return
        }
        val current = _uiState.value.layers
        pushUndoSnapshot(current)
        _uiState.update { state ->
            val updated = state.layers.map { layer ->
                if (layer.id == layerId && !layer.isBase) layer.copy(name = clean) else layer
            }
            state.copy(
                layers = updated,
                renameLayerTarget = null,
                canUndo = undoStack.isNotEmpty(),
            )
        }
        dirtyLayers = true
        scheduleSave()
    }

    fun deleteLayer(layerId: String) {
        val current = _uiState.value
        val idx = current.layers.indexOfFirst { it.id == layerId }
        if (idx == -1 || current.layers[idx].isBase) return
        pushUndoSnapshot(current.layers)
        val remaining = current.layers.filterNot { it.id == layerId }
        val nextActiveId = if (current.activeLayerId == layerId) {
            val fallbackIdx = (idx - 1).coerceIn(0, remaining.lastIndex)
            remaining[fallbackIdx].id
        } else {
            current.activeLayerId
        }
        _uiState.update {
            it.copy(
                layers = remaining,
                activeLayerId = nextActiveId,
                canUndo = undoStack.isNotEmpty(),
                lineRevision = it.lineRevision + 1,
            )
        }
        dirtyLayers = true
        scheduleSave()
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
        val rounded = round((current + delta) * 10f) / 10f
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
            val transparent = withContext(Dispatchers.Default) {
                val rendered = BitmapCodec.rawImageToBitmap(converter.renderLines(ink, clamped))
                rawRenderedLines = rendered
                val baseWithLegacy = BitmapCodec.compositeLineWithEraser(rendered, legacyEraserMask)
                val out = BitmapCodec.toTransparentInkBitmap(baseWithLegacy)
                baseWithLegacy.recycle()
                out
            }
            dirtyLayers = true
            _uiState.update {
                it.copy(
                    transparentBaseInkBitmap = transparent,
                    lineRevision = it.lineRevision + 1,
                )
            }
            scheduleSave()
        }
    }

    fun beginManualStroke(
        basePt: Point2D,
        brushRadiusBasePx: Float,
        isDrawInk: Boolean,
    ) {
        val state = _uiState.value
        val targetLayer = state.activeLayer ?: return
        preStrokeLayersSnapshot = state.layers
        activeStrokeLayerId = targetLayer.id
        activeStrokeIsDraw = isDrawInk
        activeStrokeRadiusBasePx = brushRadiusBasePx.coerceAtLeast(0.8f)
        activePoints.clear()
        activePoints.add(basePt)

        val unhiddenLayers = if (!targetLayer.isVisible) {
            state.layers.map { if (it.id == targetLayer.id) it.copy(isVisible = true) else it }
        } else {
            state.layers
        }
        val activeStroke = ActiveManualStroke(
            layerId = targetLayer.id,
            stroke = ManualStroke(
                isDrawInk = isDrawInk,
                radiusBasePx = activeStrokeRadiusBasePx,
                points = activePoints.toList(),
            ),
        )
        _uiState.update {
            it.copy(
                layers = unhiddenLayers,
                activeStroke = activeStroke,
                lineRevision = it.lineRevision + 1,
            )
        }
    }

    fun continueManualStroke(
        basePt: Point2D,
        brushRadiusBasePx: Float,
        isDrawInk: Boolean,
    ) {
        val layerId = activeStrokeLayerId ?: return
        val lastPt = activePoints.lastOrNull()
        val minDist = (0.4f * activeStrokeRadiusBasePx).coerceIn(0.35f, 2.0f)
        if (lastPt != null && hypot(basePt.x - lastPt.x, basePt.y - lastPt.y) < minDist) {
            return
        }
        activePoints.add(basePt)
        val activeStroke = ActiveManualStroke(
            layerId = layerId,
            stroke = ManualStroke(
                isDrawInk = isDrawInk,
                radiusBasePx = brushRadiusBasePx.coerceAtLeast(0.8f),
                points = activePoints.toList(),
            ),
        )
        _uiState.update {
            it.copy(
                activeStroke = activeStroke,
                lineRevision = it.lineRevision + 1,
            )
        }
    }

    fun endManualStroke() {
        val layerId = activeStrokeLayerId ?: return
        val snapshot = preStrokeLayersSnapshot
        val pointsCopy = activePoints.toList()
        val stroke = if (pointsCopy.isNotEmpty()) {
            ManualStroke(
                isDrawInk = activeStrokeIsDraw,
                radiusBasePx = activeStrokeRadiusBasePx,
                points = pointsCopy,
            )
        } else {
            null
        }

        activeStrokeLayerId = null
        preStrokeLayersSnapshot = null
        activePoints.clear()

        if (stroke == null || snapshot == null) {
            _uiState.update { it.copy(activeStroke = null) }
            return
        }

        pushUndoSnapshot(snapshot)
        _uiState.update { state ->
            val updatedLayers = state.layers.map { layer ->
                if (layer.id == layerId) {
                    layer.copy(isVisible = true, strokes = layer.strokes + stroke)
                } else {
                    layer
                }
            }
            state.copy(
                layers = updatedLayers,
                activeStroke = null,
                canUndo = undoStack.isNotEmpty(),
                lineRevision = state.lineRevision + 1,
            )
        }
        dirtyLayers = true
        scheduleSave()
    }

    fun cancelManualStroke() {
        val snapshot = preStrokeLayersSnapshot
        activeStrokeLayerId = null
        preStrokeLayersSnapshot = null
        activePoints.clear()
        _uiState.update { state ->
            state.copy(
                layers = snapshot ?: state.layers,
                activeStroke = null,
                lineRevision = state.lineRevision + 1,
            )
        }
    }

    fun undoErase() {
        val prev = undoStack.removeLastOrNull() ?: return
        val curActive = _uiState.value.activeLayerId
        val safeActive = if (prev.any { it.id == curActive }) curActive else prev.last().id
        _uiState.update {
            it.copy(
                layers = prev,
                activeLayerId = safeActive,
                canUndo = undoStack.isNotEmpty(),
                lineRevision = it.lineRevision + 1,
            )
        }
        dirtyLayers = true
        scheduleSave()
    }

    fun requestResetRefine() {
        _uiState.update { it.copy(showResetConfirmDialog = true) }
    }

    fun dismissResetConfirm() {
        _uiState.update { it.copy(showResetConfirmDialog = false) }
    }

    fun confirmResetRefine() {
        val current = _uiState.value
        pushUndoSnapshot(current.layers)
        legacyEraserMask?.recycle()
        legacyEraserMask = null
        deleteLegacyMaskOnSave = true
        nextLayerNumber = 2
        val freshLayers = DrawingLayer.defaultLayers()
        _uiState.update {
            it.copy(
                layers = freshLayers,
                activeLayerId = "layer_1",
                showResetConfirmDialog = false,
                canUndo = undoStack.isNotEmpty(),
                lineRevision = it.lineRevision + 1,
            )
        }
        updateProject { it.copy(thickness = 3) }
        dirtyLayers = true

        val ink = cachedInkMap
        if (ink != null) {
            viewModelScope.launch {
                val transparent = withContext(Dispatchers.Default) {
                    val rendered = BitmapCodec.rawImageToBitmap(converter.renderLines(ink, 3))
                    rawRenderedLines = rendered
                    BitmapCodec.toTransparentInkBitmap(rendered)
                }
                _uiState.update {
                    it.copy(
                        transparentBaseInkBitmap = transparent,
                        lineRevision = it.lineRevision + 1,
                    )
                }
                scheduleSave(immediate = true)
            }
        } else {
            scheduleSave(immediate = true)
        }
    }

    private fun pushUndoSnapshot(layers: List<DrawingLayer>) {
        undoStack.addLast(layers)
        while (undoStack.size > MAX_UNDO_STEPS) {
            undoStack.removeFirst()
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
        val state = _uiState.value
        val project = state.project ?: return
        val saveLayers = dirtyLayers
        val clearLegacy = deleteLegacyMaskOnSave
        val layersSnapshot = if (saveLayers) state.layers else null
        val activeIdSnapshot = state.activeLayerId
        val nextNumSnapshot = nextLayerNumber
        val baseWSnapshot = state.baseWidth
        val baseHSnapshot = state.baseHeight
        val baseInkSnapshot = if (saveLayers) {
            state.transparentBaseInkBitmap?.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            null
        }

        dirtyLayers = false
        deleteLegacyMaskOnSave = false

        withContext(Dispatchers.IO) {
            dao.update(project)
            if (clearLegacy) {
                fileStore.deleteEraserMask(project.id)
            }
            if (layersSnapshot != null) {
                val exported = PatternLayerRasterizer.renderPreviewBitmap(
                    baseWidth = baseWSnapshot,
                    baseHeight = baseHSnapshot,
                    transparentBaseInk = baseInkSnapshot,
                    layers = layersSnapshot,
                )
                baseInkSnapshot?.recycle()
                fileStore.saveLinePreview(project.id, exported.bitmap)
                exported.bitmap.recycle()
                layersStore.save(
                    project.id,
                    StoredProjectLayers(
                        layers = layersSnapshot,
                        activeLayerId = activeIdSnapshot,
                        nextLayerNumber = nextNumSnapshot,
                        lineWidthScale = exported.widthScaleRatio,
                    ),
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        val state = _uiState.value
        val project = state.project ?: return
        val saveLayers = dirtyLayers
        val clearLegacy = deleteLegacyMaskOnSave
        val layersSnapshot = if (saveLayers) state.layers else null
        val activeIdSnapshot = state.activeLayerId
        val nextNumSnapshot = nextLayerNumber
        val baseWSnapshot = state.baseWidth
        val baseHSnapshot = state.baseHeight
        val baseInkSnapshot = if (saveLayers) {
            state.transparentBaseInkBitmap?.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            null
        }

        runBlocking(Dispatchers.IO) {
            dao.update(project)
            if (clearLegacy) {
                fileStore.deleteEraserMask(project.id)
            }
            if (layersSnapshot != null) {
                val exported = PatternLayerRasterizer.renderPreviewBitmap(
                    baseWidth = baseWSnapshot,
                    baseHeight = baseHSnapshot,
                    transparentBaseInk = baseInkSnapshot,
                    layers = layersSnapshot,
                )
                baseInkSnapshot?.recycle()
                fileStore.saveLinePreview(project.id, exported.bitmap)
                exported.bitmap.recycle()
                layersStore.save(
                    project.id,
                    StoredProjectLayers(
                        layers = layersSnapshot,
                        activeLayerId = activeIdSnapshot,
                        nextLayerNumber = nextNumSnapshot,
                        lineWidthScale = exported.widthScaleRatio,
                    ),
                )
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
        private const val MAX_UNDO_STEPS = 30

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
