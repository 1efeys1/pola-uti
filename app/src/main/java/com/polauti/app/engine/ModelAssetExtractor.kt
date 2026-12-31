package com.polauti.app.engine

import android.content.Context
import java.io.File
import java.io.FileOutputStream

class ModelAssetExtractor(private val context: Context) {
    private val targetDir = File(context.cacheDir, "models").apply { mkdirs() }

    fun getModelFile(modelName: String): File {
        val outFile = File(targetDir, modelName)
        val assetPath = "models/$modelName"
        if (!outFile.exists() || outFile.length() == 0L) {
            context.assets.open(assetPath).use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
        }
        return outFile
    }
}
