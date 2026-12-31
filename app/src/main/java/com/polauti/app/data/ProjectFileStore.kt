package com.polauti.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.polauti.app.engine.InkMap
import com.polauti.app.engine.InkMapCacheStore
import java.io.File
import java.io.FileOutputStream

class ProjectFileStore(context: Context) {
    private val rootDir = File(context.filesDir, "projects").apply { mkdirs() }

    fun projectDir(projectId: Long): File {
        return File(rootDir, projectId.toString()).apply { mkdirs() }
    }

    fun originalCropFile(projectId: Long): File = File(projectDir(projectId), "original_crop.jpg")
    fun fusedInkFile(projectId: Long): File = File(projectDir(projectId), "fused_ink.bin")
    fun eraserMaskFile(projectId: Long): File = File(projectDir(projectId), "eraser_mask.png")
    fun linePreviewFile(projectId: Long): File = File(projectDir(projectId), "line_preview.png")

    fun saveOriginalCrop(projectId: Long, bitmap: Bitmap) {
        saveJpeg(originalCropFile(projectId), bitmap, quality = 92)
    }

    fun loadOriginalCrop(projectId: Long): Bitmap? {
        val file = originalCropFile(projectId)
        return if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    fun saveInkMap(projectId: Long, inkMap: InkMap) {
        InkMapCacheStore.write(fusedInkFile(projectId), inkMap)
    }

    fun loadInkMap(projectId: Long): InkMap? = InkMapCacheStore.read(fusedInkFile(projectId))

    fun saveEraserMask(projectId: Long, mask: Bitmap) {
        savePng(eraserMaskFile(projectId), mask)
    }

    fun loadEraserMask(projectId: Long): Bitmap? {
        val file = eraserMaskFile(projectId)
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inMutable = true
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    fun deleteEraserMask(projectId: Long) {
        val file = eraserMaskFile(projectId)
        if (file.exists()) file.delete()
    }

    fun saveLinePreview(projectId: Long, bitmap: Bitmap) {
        savePng(linePreviewFile(projectId), bitmap)
    }

    fun loadLinePreview(projectId: Long): Bitmap? {
        val file = linePreviewFile(projectId)
        return if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    fun deleteProjectFiles(projectId: Long) {
        val dir = File(rootDir, projectId.toString())
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    private fun saveJpeg(file: File, bitmap: Bitmap, quality: Int) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
    }

    private fun savePng(file: File, bitmap: Bitmap) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}
