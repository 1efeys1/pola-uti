package com.polauti.app.ui.gallery

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.polauti.app.PolaUtiApp
import com.polauti.app.data.ProjectEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GalleryFilter { ALL, FAVORITE, DONE }

data class GalleryUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val allCount: Int = 0,
    val favCount: Int = 0,
    val doneCount: Int = 0,
    val filter: GalleryFilter = GalleryFilter.ALL,
    val showCalibrationDialog: Boolean = false,
    val pxPerCm: Float = 60f,
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PolaUtiApp
    private val dao = app.database.projectDao()
    private val fileStore = app.fileStore
    private val rulerStore = app.rulerStore

    private val _filter = MutableStateFlow(GalleryFilter.ALL)
    private val _showCalibration = MutableStateFlow(false)

    val uiState: StateFlow<GalleryUiState> = combine(
        dao.observeAll(),
        _filter,
        _showCalibration,
        rulerStore.pxPerCm,
    ) { all, filter, showCalib, pxPerCm ->
        val filtered = when (filter) {
            GalleryFilter.ALL -> all
            GalleryFilter.FAVORITE -> all.filter { it.isFavorite }
            GalleryFilter.DONE -> all.filter { it.isDone }
        }
        GalleryUiState(
            projects = filtered,
            allCount = all.size,
            favCount = all.count { it.isFavorite },
            doneCount = all.count { it.isDone },
            filter = filter,
            showCalibrationDialog = showCalib,
            pxPerCm = pxPerCm,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GalleryUiState(pxPerCm = rulerStore.pxPerCm.value),
    )

    val defaultPxPerCm: Float get() = rulerStore.defaultPxPerCm

    fun setFilter(filter: GalleryFilter) {
        _filter.value = filter
    }

    fun openCalibration() {
        _showCalibration.value = true
    }

    fun closeCalibration() {
        _showCalibration.value = false
    }

    fun saveCalibration(pxPerCm: Float) {
        rulerStore.save(pxPerCm)
        _showCalibration.value = false
    }

    fun resetCalibration(): Float {
        rulerStore.resetToDefault()
        return rulerStore.defaultPxPerCm
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteById(projectId)
            fileStore.deleteProjectFiles(projectId)
        }
    }

    fun previewFilePath(projectId: Long): String {
        val lineFile = fileStore.linePreviewFile(projectId)
        if (lineFile.exists()) return lineFile.absolutePath
        return fileStore.originalCropFile(projectId).absolutePath
    }
}
