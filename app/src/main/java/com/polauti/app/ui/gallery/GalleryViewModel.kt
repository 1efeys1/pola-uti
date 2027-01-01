package com.polauti.app.ui.gallery

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.polauti.app.BuildConfig
import com.polauti.app.PolaUtiApp
import com.polauti.app.data.ProjectEntity
import com.polauti.app.updater.ApkUpdateInstaller
import com.polauti.app.updater.AvailableUpdate
import com.polauti.app.updater.GithubReleaseChecker
import com.polauti.app.updater.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class GalleryFilter { ALL, FAVORITE, DONE }

data class UpdateBannerState(
    val update: AvailableUpdate,
    val isDownloading: Boolean = false,
    val progressPercent: Int = 0,
    val statusHint: String? = null,
)

sealed interface ManualVersionCheckUi {
    data object Hidden : ManualVersionCheckUi
    data object Checking : ManualVersionCheckUi
    data class UpToDate(val latestTag: String) : ManualVersionCheckUi
    data class UpdateFound(val update: AvailableUpdate) : ManualVersionCheckUi
    data class Failed(val reason: String) : ManualVersionCheckUi
}

data class GalleryUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val allCount: Int = 0,
    val favCount: Int = 0,
    val doneCount: Int = 0,
    val filter: GalleryFilter = GalleryFilter.ALL,
    val showCalibrationDialog: Boolean = false,
    val pxPerCm: Float = 60f,
    val draftCount: Int = 0,
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val updateBanner: UpdateBannerState? = null,
    val versionCheckDialog: ManualVersionCheckUi = ManualVersionCheckUi.Hidden,
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PolaUtiApp
    private val dao = app.database.projectDao()
    private val fileStore = app.fileStore
    private val rulerStore = app.rulerStore
    private val draftStore = app.a4DraftStore

    private val _filter = MutableStateFlow(GalleryFilter.ALL)
    private val _showCalibration = MutableStateFlow(false)
    private val _updateBanner = MutableStateFlow<UpdateBannerState?>(null)
    private val _versionCheckDialog = MutableStateFlow<ManualVersionCheckUi>(ManualVersionCheckUi.Hidden)

    private var pendingInstallFile: File? = null
    private var checkedUpdateOnce = false

    val uiState: StateFlow<GalleryUiState> = combine(
        dao.observeAll(),
        _filter,
        _showCalibration,
        rulerStore.pxPerCm,
        draftStore.draftCount,
        _updateBanner,
        _versionCheckDialog,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<ProjectEntity>
        val filter = values[1] as GalleryFilter
        val showCalib = values[2] as Boolean
        val pxPerCm = values[3] as Float
        val draftCount = values[4] as Int
        val banner = values[5] as UpdateBannerState?
        val dialog = values[6] as ManualVersionCheckUi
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
            draftCount = draftCount,
            currentVersion = BuildConfig.VERSION_NAME,
            updateBanner = banner,
            versionCheckDialog = dialog,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GalleryUiState(
            pxPerCm = rulerStore.pxPerCm.value,
            draftCount = draftStore.draftCount.value,
            currentVersion = BuildConfig.VERSION_NAME,
        ),
    )

    val defaultPxPerCm: Float get() = rulerStore.defaultPxPerCm

    init {
        checkForUpdatesSilently()
    }

    private fun checkForUpdatesSilently() {
        if (checkedUpdateOnce) return
        checkedUpdateOnce = true
        viewModelScope.launch {
            val found = GithubReleaseChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
            if (found != null) {
                _updateBanner.value = UpdateBannerState(update = found)
            }
        }
    }

    fun openAndCheckVersion() {
        _versionCheckDialog.value = ManualVersionCheckUi.Checking
        viewModelScope.launch {
            when (val result = GithubReleaseChecker.checkLatestReleaseDetailed(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpToDate -> {
                    _versionCheckDialog.value = ManualVersionCheckUi.UpToDate(result.latestTag)
                }

                is UpdateCheckResult.UpdateAvailable -> {
                    if (_updateBanner.value?.isDownloading != true) {
                        _updateBanner.value = UpdateBannerState(update = result.update)
                    }
                    _versionCheckDialog.value = ManualVersionCheckUi.UpdateFound(result.update)
                }

                is UpdateCheckResult.Error -> {
                    _versionCheckDialog.value = ManualVersionCheckUi.Failed(result.message)
                }
            }
        }
    }

    fun dismissVersionCheckDialog() {
        _versionCheckDialog.value = ManualVersionCheckUi.Hidden
    }

    fun openReleaseBrowserFallback(url: String = GithubReleaseChecker.LATEST_WEB_RELEASE_URL) {
        val result = ApkUpdateInstaller.openReleaseInBrowser(app, url)
        if (result.isFailure) {
            _updateBanner.update {
                it?.copy(
                    statusHint = "Tidak dapat membuka browser di perangkat ini.",
                )
            }
            if (_versionCheckDialog.value is ManualVersionCheckUi.Failed) {
                _versionCheckDialog.value = ManualVersionCheckUi.Failed(
                    "Tidak dapat membuka browser di perangkat ini. Buka manual: $url",
                )
            }
        }
    }

    fun startUpdateDownload() {
        val current = _updateBanner.value ?: return
        if (current.isDownloading) return

        viewModelScope.launch {
            _updateBanner.update {
                it?.copy(isDownloading = true, progressPercent = 0, statusHint = null)
            }
            val result = ApkUpdateInstaller.downloadApk(
                context = app,
                update = current.update,
                onProgress = { pct ->
                    _updateBanner.update { it?.copy(progressPercent = pct) }
                },
            )
            result.onSuccess { apkFile ->
                if (ApkUpdateInstaller.canInstallPackages(app)) {
                    _updateBanner.update { it?.copy(isDownloading = false, progressPercent = 100) }
                    val launchResult = ApkUpdateInstaller.launchInstaller(app, apkFile)
                    if (launchResult.isFailure) {
                        _updateBanner.update {
                            it?.copy(
                                statusHint = "Tidak dapat membuka pemasang APK. Coba tombol Unduh lewat Browser.",
                            )
                        }
                    }
                } else {
                    pendingInstallFile = apkFile
                    val settingsResult = ApkUpdateInstaller.launchInstallPermissionSettings(app)
                    _updateBanner.update {
                        it?.copy(
                            isDownloading = false,
                            progressPercent = 100,
                            statusHint = if (settingsResult.isSuccess) {
                                "Aktifkan izin \"Instal aplikasi tidak dikenal\", lalu kembali ke Pola Uti."
                            } else {
                                "Buka Pengaturan tablet lalu aktifkan izin \"Instal aplikasi tidak dikenal\" untuk Pola Uti."
                            },
                        )
                    }
                }
            }.onFailure { err ->
                val detail = err.message?.takeIf { it.isNotBlank() }
                _updateBanner.update {
                    it?.copy(
                        isDownloading = false,
                        progressPercent = 0,
                        statusHint = if (detail != null) {
                            "Unduhan gagal: $detail"
                        } else {
                            "Unduhan gagal. Pastikan internet stabil lalu coba lagi."
                        },
                    )
                }
            }
        }
    }

    fun onHostResumed() {
        val apk = pendingInstallFile ?: return
        if (apk.exists() && ApkUpdateInstaller.canInstallPackages(app)) {
            pendingInstallFile = null
            val launchResult = ApkUpdateInstaller.launchInstaller(app, apk)
            _updateBanner.update {
                it?.copy(
                    statusHint = if (launchResult.isFailure) {
                        "Tidak dapat membuka pemasang APK. Coba tombol Unduh lewat Browser."
                    } else {
                        null
                    },
                )
            }
        }
    }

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
