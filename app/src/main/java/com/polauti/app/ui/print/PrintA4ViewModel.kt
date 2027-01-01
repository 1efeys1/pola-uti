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
    val contentMode: PrintContentMode = PrintContentMode.LINE,
    val lineBitmaps: Map<Long, Bitmap> = emptyMap(),
    val originalBitmaps: Map<Long, Bitmap> = emptyMap(),
    val statusMessage: String? = null,
    val isExporting: Boolean = false,
) {
    val activeBitmaps: Map<Long, Bitmap>
        get() = if (contentMode == PrintContentMode.ORIGINAL) originalBitmaps else lineBitmaps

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

    private val _uiState = MutableStateFlow(PrintA4UiState())
    val uiState: StateFlow<PrintA4UiState> = _uiState.asStateFlow()

    private var nextUid = 1L

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val allProjects = withContext(Dispatchers.IO) { dao.observeAll().first() }
            val (lineMap, originalMap) = withContext(Dispatchers.IO) {
                val lines = HashMap<Long, Bitmap>(allProjects.size)
                val originals = HashMap<Long, Bitmap>(allProjects.size)
                for (p in allProjects) {
                    val lineBmp = fileStore.loadLinePreview(p.id)
                    val origBmp = fileStore.loadOriginalCrop(p.id)
                    if (lineBmp != null || origBmp != null) {
                        lines[p.id] = lineBmp ?: origBmp!!
                        originals[p.id] = origBmp ?: lineBmp!!
                    }
                }
                lines to originals
            }
            val initialProject = allProjects.firstOrNull { it.id == initialProjectId } ?: allProjects.firstOrNull()
            val initialItems = if (initialProject != null) {
                listOf(
                    PrintSheetItem(
                        uid = nextUid++,
                        projectId = initialProject.id,
                        title = initialProject.title,
                        aspectRatio = initialProject.aspectRatio,
                        xCm = A4Spec.SAFE_MARGIN_CM,
                        yCm = A4Spec.SAFE_MARGIN_CM,
                        widthCm = initialProject.widthCm.coerceIn(A4Spec.MIN_ITEM_WIDTH_CM, A4Spec.MAX_ITEM_WIDTH_CM),
                        rotationDeg = 0,
                        isMirrored = initialProject.isMirrored,
                    ),
                )
            } else {
                emptyList()
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    availableProjects = allProjects,
                    sheetItems = initialItems,
                    selectedUid = initialItems.firstOrNull()?.uid,
                    lineBitmaps = lineMap,
                    originalBitmaps = originalMap,
                )
            }
        }
    }

    fun setContentMode(mode: PrintContentMode) {
        _uiState.update { it.copy(contentMode = mode) }
    }

    fun selectItem(uid: Long) {
        _uiState.update { it.copy(selectedUid = uid) }
    }

    fun addMotif(project: ProjectEntity) {
        val current = _uiState.value
        val offset = ((current.sheetItems.size % 4) * 1.4f)
        val width = project.widthCm.coerceIn(A4Spec.MIN_ITEM_WIDTH_CM, 10.0f)
        val newItem = PrintSheetItem(
            uid = nextUid++,
            projectId = project.id,
            title = project.title,
            aspectRatio = project.aspectRatio,
            xCm = (A4Spec.SAFE_MARGIN_CM + offset).coerceAtMost((A4Spec.MAX_X_CM - width).coerceAtLeast(A4Spec.SAFE_MARGIN_CM)),
            yCm = (A4Spec.SAFE_MARGIN_CM + offset * 1.5f).coerceAtMost((A4Spec.MAX_Y_CM - width / project.aspectRatio.coerceAtLeast(0.1f)).coerceAtLeast(A4Spec.SAFE_MARGIN_CM)),
            widthCm = width,
            rotationDeg = 0,
            isMirrored = project.isMirrored,
        )
        _uiState.update {
            it.copy(
                sheetItems = it.sheetItems + newItem,
                selectedUid = newItem.uid,
                statusMessage = "\"${project.title}\" ditambahkan ke kertas A4",
            )
        }
    }

    fun moveItem(uid: Long, deltaXCm: Float, deltaYCm: Float) {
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
            state.copy(sheetItems = updated, selectedUid = uid)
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
        if (current.sheetItems.size <= 1) {
            _uiState.update { it.copy(statusMessage = "Minimal harus ada 1 motif di kertas A4") }
            return
        }
        val remaining = current.sheetItems.filterNot { it.uid == uid }
        _uiState.update {
            it.copy(
                sheetItems = remaining,
                selectedUid = remaining.firstOrNull()?.uid,
            )
        }
    }

    fun autoPack() {
        _uiState.update { state ->
            state.copy(
                sheetItems = A4ShelfPacker.pack(state.sheetItems),
                statusMessage = "Motif disusun rapi otomatis di kertas A4",
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun printDirect(activity: Activity) {
        val state = _uiState.value
        val items = state.sheetItems
        if (items.isEmpty()) return
        val mode = state.contentMode
        val isColor = mode == PrintContentMode.ORIGINAL
        val jobName = if (isColor) "PolaUti_A4_Warna" else "PolaUti_A4_Garis"
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val pdfBytes = withContext(Dispatchers.Default) {
                A4PdfGenerator.generate(items) { id -> loadBitmapForMode(id, mode) }
            }
            _uiState.update { it.copy(isExporting = false) }
            A4PrintController.printDirect(activity, jobName, pdfBytes, colorPrint = isColor)
        }
    }

    fun savePdf() {
        val state = _uiState.value
        val items = state.sheetItems
        if (items.isEmpty()) return
        val mode = state.contentMode
        val suffix = if (mode == PrintContentMode.ORIGINAL) "Warna" else "Garis"
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val result = withContext(Dispatchers.IO) {
                val pdfBytes = A4PdfGenerator.generate(items) { id -> loadBitmapForMode(id, mode) }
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

    private fun loadBitmapForMode(projectId: Long, mode: PrintContentMode): Bitmap? {
        return if (mode == PrintContentMode.ORIGINAL) {
            fileStore.loadOriginalCrop(projectId) ?: fileStore.loadLinePreview(projectId)
        } else {
            fileStore.loadLinePreview(projectId) ?: fileStore.loadOriginalCrop(projectId)
        }
    }

    private fun updateSelectedItem(transform: (PrintSheetItem) -> PrintSheetItem) {
        val uid = _uiState.value.selectedUid ?: return
        _uiState.update { state ->
            state.copy(
                sheetItems = state.sheetItems.map { item ->
                    if (item.uid == uid) transform(item) else item
                },
            )
        }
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
