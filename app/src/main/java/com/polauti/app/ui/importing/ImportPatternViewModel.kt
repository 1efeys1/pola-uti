package com.polauti.app.ui.importing

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.polauti.app.PolaUtiApp
import com.polauti.app.data.ProjectEntity
import com.polauti.app.engine.BitmapCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class NormalizedCropRect(
    val left: Float = 0.12f,
    val top: Float = 0.12f,
    val right: Float = 0.88f,
    val bottom: Float = 0.88f,
) {
    fun toRectF(): RectF = RectF(left, top, right, bottom)
}

data class ImportUiState(
    val previewBitmap: Bitmap? = null,
    val title: String = "",
    val angleDeg: Float = 0f,
    val cropRect: NormalizedCropRect = NormalizedCropRect(),
    val isConverting: Boolean = false,
    val errorMessage: String? = null,
)

class ImportPatternViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PolaUtiApp
    private val dao = app.database.projectDao()
    private val fileStore = app.fileStore
    private val converter = app.patternConverter

    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    fun loadImageFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    BitmapCodec.loadBitmapFromUri(app, uri, maxSide = 1600)
                }
            }
            handleLoadResult(result, sourceLabel = uri.toString())
        }
    }

    fun loadImageFromFile(file: File) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching { BitmapCodec.decodeBitmapFromFile(file, maxSide = 1600) }
            }
            handleLoadResult(result, sourceLabel = file.absolutePath)
        }
    }

    private fun handleLoadResult(result: Result<Bitmap>, sourceLabel: String) {
        result.onSuccess { loaded ->
            _uiState.update {
                it.copy(
                    previewBitmap = loaded,
                    angleDeg = 0f,
                    cropRect = NormalizedCropRect(),
                    errorMessage = null,
                )
            }
        }.onFailure { err ->
            Log.e("PolaUtiImport", "Failed to load image from $sourceLabel", err)
            val reason = err.localizedMessage?.takeIf { it.isNotBlank() } ?: err.javaClass.simpleName
            _uiState.update {
                it.copy(errorMessage = "Foto tidak bisa dibuka ($reason). Silakan coba foto lain.")
            }
        }
    }

    fun updateTitle(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun updateAngle(angleDeg: Float) {
        _uiState.update { it.copy(angleDeg = angleDeg.coerceIn(-45f, 45f)) }
    }

    fun stepAngle(delta: Float) {
        _uiState.update { it.copy(angleDeg = (it.angleDeg + delta).coerceIn(-45f, 45f)) }
    }

    fun updateCropRect(rect: NormalizedCropRect) {
        _uiState.update { it.copy(cropRect = rect) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun convertAndSave(onCreated: (Long) -> Unit) {
        val current = _uiState.value
        val source = current.previewBitmap ?: return
        if (current.isConverting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isConverting = true, errorMessage = null) }
            val result = runCatching {
                val croppedBitmap = withContext(Dispatchers.Default) {
                    BitmapCodec.cropAndRotateBitmap(
                        source = source,
                        angleDeg = current.angleDeg,
                        cropRectNorm = current.cropRect.toRectF(),
                        maxOutputSide = 1024,
                    )
                }
                val rawInput = withContext(Dispatchers.Default) {
                    BitmapCodec.bitmapToRawImage(croppedBitmap)
                }
                val inkMap = converter.extractInkMap(rawInput)
                val renderedRaw = withContext(Dispatchers.Default) {
                    converter.renderLines(inkMap, thickness = 3)
                }
                val lineBitmap = withContext(Dispatchers.Default) {
                    BitmapCodec.rawImageToBitmap(renderedRaw)
                }

                val newId = withContext(Dispatchers.IO) {
                    val count = dao.count()
                    val cleanTitle = current.title.trim().ifEmpty { "Pola Sulam #${count + 1}" }
                    val aspect = croppedBitmap.width.toFloat() / croppedBitmap.height.toFloat()
                    val now = System.currentTimeMillis()
                    val id = dao.insert(
                        ProjectEntity(
                            title = cleanTitle,
                            aspectRatio = aspect,
                            widthCm = 12.0f,
                            thickness = 3,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    )
                    fileStore.saveOriginalCrop(id, croppedBitmap)
                    fileStore.saveInkMap(id, inkMap)
                    fileStore.saveLinePreview(id, lineBitmap)
                    id
                }
                newId
            }

            result.onSuccess { newId ->
                _uiState.update { it.copy(isConverting = false) }
                onCreated(newId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isConverting = false,
                        errorMessage = "Gagal membuat garis pola: ${err.localizedMessage ?: "terjadi kesalahan"}",
                    )
                }
            }
        }
    }
}
