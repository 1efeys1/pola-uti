package com.polauti.app.ui.print

import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.polauti.app.PolaUtiApp
import com.polauti.app.data.ProjectEntity
import com.polauti.app.print.A4PdfGenerator
import com.polauti.app.print.A4PrintController
import com.polauti.app.print.A4ShelfPacker
import com.polauti.app.print.A4Spec
import com.polauti.app.print.PrintContentMode
import com.polauti.app.print.PrintSheetItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PrintA4UiState(
    val isLoading: Boolean = true,
    val availableProjects: List<ProjectEntity> = emptyList(),
    val sheetItems: List<PrintSheetItem> = emptyList(),
    val selectedUid: Long? = null,
    val lineBitmaps: Map<Long, Bitmap> = emptyMap(),
    val originalBitmaps: Map<Long, Bitmap> = emptyMap(),
    val statusMessage: String? = null,
    val isExporting: Boolean = false,
) {
    val selectedItem: PrintSheetItem?
        get() = sheetItems.firstOrNull { it.uid == selectedUid }
}

class PrintA4ViewModel(
    application: Application,
    private val initialProjectId: Long,
) : AndroidViewModel(application) {

    private val app = application as PolaUtiApp
    private val dao = app.database.projectDao()
    private val fileStore = app.fileStore
    private val layersStore = app.layersStore
    private val draftStore = app.a4DraftStore

    private val _uiState = MutableStateFlow(PrintA4UiState())
    val uiState: StateFlow<PrintA4UiState> = _uiState.asStateFlow()

    private var lineWidthScales: Map<Long, Float> = emptyMap()
    private var nextUid = 1L

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val allProjects = withContext(Dispatchers.IO) { dao.observeAll().first() }
            val projectsById = allProjects.associateBy { it.id }

            val (lineMap, originalMap, scaleMap) = withContext(Dispatchers.IO) {
                val lines = HashMap<Long, Bitmap>(allProjects.size)
                val originals = HashMap<Long, Bitmap>(allProjects.size)
                val scales = HashMap<Long, Float>(allProjects.size)
                for (p in allProjects) {
                    val lineBmp = fileStore.loadLinePreview(p.id)
                    val origBmp = fileStore.loadOriginalCrop(p.id)
                    if (lineBmp != null || origBmp != null) {
                        lines[p.id] = lineBmp ?: origBmp!!
                        originals[p.id] = origBmp ?: lineBmp!!
                    }
                    scales[p.id] = layersStore.loadLineWidthScale(p.id)
                }
                Triple(lines, originals, scales)
            }
            lineWidthScales = scaleMap

            val savedDraft = withContext(Dispatchers.IO) { draftStore.loadDraft(projectsById) }.map { item ->
                item.copy(
                    aspectRatio = bitmapAspectFor(
                        projectId = item.projectId,
                        mode = item.contentMode,
                        lineMap = lineMap,
                        originalMap = originalMap,
                        fallback = item.aspectRatio,
                    ),
                )
            }
            nextUid = (savedDraft.maxOfOrNull { it.uid } ?: 0L) + 1L

            var mergedItems = savedDraft
            var initialSelectedUid = savedDraft.firstOrNull()?.uid
            var hintMessage: String? = null

            if (initialProjectId > 0L) {
                val existing = savedDraft.firstOrNull { it.projectId == initialProjectId }
                if (existing != null) {
                    initialSelectedUid = existing.uid
                } else {
                    val project = projectsById[initialProjectId]
                    if (project != null) {
                        val added = buildNewSheetItem(project, savedDraft.size, lineMap, originalMap)
                        mergedItems = savedDraft + added
                        initialSelectedUid = added.uid
                        draftStore.saveDraft(mergedItems)
                        if (savedDraft.isNotEmpty()) {
                            hintMessage = "\"${project.title}\" ditambahkan ke draft kertas A4"
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    availableProjects = allProjects,
                    sheetItems = mergedItems,
                    selectedUid = initialSelectedUid,
                    lineBitmaps = lineMap,
                    originalBitmaps = originalMap,
                    statusMessage = hintMessage,
                )
            }
        }
    }

    private fun bitmapAspectFor(
        projectId: Long,
        mode: PrintContentMode,
        lineMap: Map<Long, Bitmap> = _uiState.value.lineBitmaps,
        originalMap: Map<Long, Bitmap> = _uiState.value.originalBitmaps,
        fallback: Float,
    ): Float {
        val bmp = if (mode == PrintContentMode.ORIGINAL) {
            originalMap[projectId] ?: lineMap[projectId]
        } else {
            lineMap[projectId] ?: originalMap[projectId]
        }
        return if (bmp != null && bmp.width > 0 && bmp.height > 0) {
            bmp.width.toFloat() / bmp.height.toFloat()
        } else {
            fallback.coerceAtLeast(0.1f)
        }
    }

    private fun buildNewSheetItem(
        project: ProjectEntity,
        existingCount: Int,
        lineMap: Map<Long, Bitmap> = _uiState.value.lineBitmaps,
        originalMap: Map<Long, Bitmap> = _uiState.value.originalBitmaps,
    ): PrintSheetItem {
        val offset = ((existingCount % 4) * 1.4f)
        val maxDefaultWidth = if (existingCount == 0) A4Spec.MAX_ITEM_WIDTH_CM else 10.0f
        val scale = (lineWidthScales[project.id] ?: 1.0f).coerceAtLeast(0.1f)
        val width = (project.widthCm * scale).coerceIn(A4Spec.MIN_ITEM_WIDTH_CM, maxDefaultWidth)
        val aspect = bitmapAspectFor(
            projectId = project.id,
            mode = PrintContentMode.LINE,
            lineMap = lineMap,
            originalMap = originalMap,
            fallback = project.aspectRatio,
        )
        val maxX = (A4Spec.MAX_X_CM - width).coerceAtLeast(A4Spec.SAFE_MARGIN_CM)
        val maxY = (A4Spec.MAX_Y_CM - width / aspect).coerceAtLeast(A4Spec.SAFE_MARGIN_CM)
        return PrintSheetItem(
            uid = nextUid++,
            projectId = project.id,
            title = project.title,
            aspectRatio = aspect,
            xCm = (A4Spec.SAFE_MARGIN_CM + offset).coerceAtMost(maxX),
            yCm = (A4Spec.SAFE_MARGIN_CM + offset * 1.5f).coerceAtMost(maxY),
            widthCm = width,
            rotationDeg = 0,
            isMirrored = project.isMirrored,
            contentMode = PrintContentMode.LINE,
        )
    }

    fun selectItem(uid: Long) {
        _uiState.update { it.copy(selectedUid = uid) }
    }

    fun addMotif(project: ProjectEntity) {
        val current = _uiState.value
        val newItem = buildNewSheetItem(project, current.sheetItems.size)
        val updated = current.sheetItems + newItem
        draftStore.saveDraft(updated)
        _uiState.update {
            it.copy(
                sheetItems = updated,
                selectedUid = newItem.uid,
                statusMessage = "\"${project.title}\" ditambahkan ke draft A4",
            )
        }
    }

    fun moveItem(uid: Long, deltaXCm: Float, deltaYCm: Float) {
        var updatedList: List<PrintSheetItem>? = null
        _uiState.update { state ->
            val updated = state.sheetItems.map { item ->
                if (item.uid != uid) {
                    item
                } else {
                    val maxX = (A4Spec.WIDTH_CM - item.placedWidthCm - 0.3f).coerceAtLeast(0.3f)
                    val maxY = (A4Spec.MAX_Y_CM - item.placedHeightCm).coerceAtLeast(0.3f)
                    item.copy(
                        xCm = (item.xCm + deltaXCm).coerceIn(0.3f, maxX),
                        yCm = (item.yCm + deltaYCm).coerceIn(0.3f, maxY),
                    )
                }
            }
            updatedList = updated
            state.copy(sheetItems = updated, selectedUid = uid)
        }
        updatedList?.let { draftStore.saveDraft(it) }
    }

    fun setSelectedContentMode(mode: PrintContentMode) {
        updateSelectedItem { item ->
            if (item.contentMode == mode) return@updateSelectedItem item
            val scale = (lineWidthScales[item.projectId] ?: 1.0f).coerceAtLeast(0.1f)
            val nextAspect = bitmapAspectFor(item.projectId, mode, fallback = item.aspectRatio)
            val nextWidth = when {
                item.contentMode == PrintContentMode.ORIGINAL && mode == PrintContentMode.LINE ->
                    item.widthCm * scale
                item.contentMode == PrintContentMode.LINE && mode == PrintContentMode.ORIGINAL ->
                    item.widthCm / scale
                else -> item.widthCm
            }.coerceIn(A4Spec.MIN_ITEM_WIDTH_CM, A4Spec.MAX_ITEM_WIDTH_CM)
            item.copy(
                contentMode = mode,
                aspectRatio = nextAspect,
                widthCm = nextWidth,
            )
        }
    }

    fun stepSelectedWidthCm(delta: Float) {
        updateSelectedItem { item ->
            val nextW = (kotlin.math.round((item.widthCm + delta) * 10f) / 10f)
                .coerceIn(A4Spec.MIN_ITEM_WIDTH_CM, A4Spec.MAX_ITEM_WIDTH_CM)
            item.copy(widthCm = nextW)
        }
    }

    fun toggleSelectedMirror() {
        updateSelectedItem { it.copy(isMirrored = !it.isMirrored) }
    }

    fun rotateSelected90() {
        updateSelectedItem { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
    }

    fun removeSelected() {
        val current = _uiState.value
        val uid = current.selectedUid ?: return
        val remaining = current.sheetItems.filterNot { it.uid == uid }
        draftStore.saveDraft(remaining)
        _uiState.update {
            it.copy(
                sheetItems = remaining,
                selectedUid = remaining.firstOrNull()?.uid,
            )
        }
    }

    fun clearSheet() {
        draftStore.clearDraft()
        _uiState.update {
            it.copy(
                sheetItems = emptyList(),
                selectedUid = null,
                statusMessage = "Draft kertas A4 dikosongkan",
            )
        }
    }

    fun autoPack() {
        val packed = A4ShelfPacker.pack(_uiState.value.sheetItems)
        draftStore.saveDraft(packed)
        _uiState.update { state ->
            state.copy(
                sheetItems = packed,
                statusMessage = "Motif disusun rapi otomatis di kertas A4",
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun printDirect(activity: Activity) {
        val items = _uiState.value.sheetItems
        if (items.isEmpty()) return
        val hasAnyColor = items.any { it.contentMode == PrintContentMode.ORIGINAL }
        val jobName = if (hasAnyColor) "PolaUti_A4_Campur" else "PolaUti_A4_Garis"
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val pdfBytes = withContext(Dispatchers.Default) {
                A4PdfGenerator.generate(items) { item -> loadBitmapForItem(item) }
            }
            _uiState.update { it.copy(isExporting = false) }
            A4PrintController.printDirect(activity, jobName, pdfBytes, colorPrint = hasAnyColor)
        }
    }

    fun savePdf() {
        val items = _uiState.value.sheetItems
        if (items.isEmpty()) return
        val hasAnyColor = items.any { it.contentMode == PrintContentMode.ORIGINAL }
        val suffix = if (hasAnyColor) "Campur" else "Garis"
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val result = withContext(Dispatchers.IO) {
                val pdfBytes = A4PdfGenerator.generate(items) { item -> loadBitmapForItem(item) }
                val fileName = "PolaUti_A4_${suffix}_${System.currentTimeMillis() / 1000}.pdf"
                A4PrintController.savePdfToDownloads(app, fileName, pdfBytes)
            }
            _uiState.update { st ->
                st.copy(
                    isExporting = false,
                    statusMessage = result.fold(
                        onSuccess = { path -> "PDF berhasil disimpan di $path" },
                        onFailure = { err -> "Gagal menyimpan PDF: ${err.localizedMessage ?: "terjadi kesalahan"}" },
                    ),
                )
            }
        }
    }

    private fun loadBitmapForItem(item: PrintSheetItem): Bitmap? {
        return if (item.contentMode == PrintContentMode.ORIGINAL) {
            fileStore.loadOriginalCrop(item.projectId) ?: fileStore.loadLinePreview(item.projectId)
        } else {
            fileStore.loadLinePreview(item.projectId) ?: fileStore.loadOriginalCrop(item.projectId)
        }
    }

    private fun updateSelectedItem(transform: (PrintSheetItem) -> PrintSheetItem) {
        val uid = _uiState.value.selectedUid ?: return
        var updatedList: List<PrintSheetItem>? = null
        _uiState.update { state ->
            val updated = state.sheetItems.map { item ->
                if (item.uid == uid) transform(item) else item
            }
            updatedList = updated
            state.copy(sheetItems = updated)
        }
        updatedList?.let { draftStore.saveDraft(it) }
    }

    companion object {
        fun factory(application: Application, initialProjectId: Long): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PrintA4ViewModel(application, initialProjectId) as T
                }
            }
        }
    }
}
