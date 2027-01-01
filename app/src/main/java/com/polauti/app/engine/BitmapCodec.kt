package com.polauti.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object BitmapCodec {
    fun copyUriToFile(context: Context, uri: Uri, destFile: File) {
        destFile.parentFile?.mkdirs()

        val copied = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val sourceFile = File(uri.path!!)
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
            }
            true
        } else {
            val resolver = context.contentResolver
            var ok = runCatching {
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
                    true
                } ?: false
            }.getOrDefault(false)

            if (!ok) {
                ok = runCatching {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        afd.createInputStream().use { input ->
                            FileOutputStream(destFile).use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
                        }
                        true
                    } ?: false
                }.getOrDefault(false)
            }

            if (!ok) {
                ok = resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
                    }
                    true
                } ?: false
            }
            ok
        }

        if (!copied || !destFile.exists() || destFile.length() == 0L) {
            throw IOException("Gagal membaca data foto dari sumber terpilih")
        }
    }

    fun loadBitmapFromUri(context: Context, uri: Uri, maxSide: Int = 1600): Bitmap {
        val stagingDir = File(context.cacheDir, "import_staging").apply { mkdirs() }
        val stagedFile = File(stagingDir, "staged_${System.nanoTime()}.img")
        try {
            copyUriToFile(context, uri, stagedFile)
            return decodeBitmapFromFile(stagedFile, maxSide = maxSide)
        } finally {
            stagedFile.delete()
        }
    }

    fun decodeBitmapFromFile(file: File, maxSide: Int = 1600): Bitmap {
        if (!file.exists() || file.length() == 0L) {
            throw IOException("File foto tidak ditemukan atau kosong")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val modern = runCatching {
                val source = ImageDecoder.createSource(file)
                val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    // Hardware bitmaps disallow getPixels() during ONNX preprocessing.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > maxSide) {
                        val scale = maxSide.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            max(1, (w * scale).roundToInt()),
                            max(1, (h * scale).roundToInt()),
                        )
                    }
                }
                ensureArgb8888(decoded)
            }
            modern.getOrNull()?.let { return it }
        }

        return decodeWithBitmapFactory(file, maxSide = maxSide)
    }

    private fun decodeWithBitmapFactory(file: File, maxSide: Int): Bitmap {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) {
            throw IOException("Format gambar tidak didukung oleh perangkat")
        }

        var sampleSize = 1
        while (max(srcW, srcH) / sampleSize > maxSide * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: throw IOException("Gagal mendecode file foto")

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val oriented = applyExifOrientation(decoded, orientation)
        if (oriented !== decoded) {
            decoded.recycle()
        }

        val largest = max(oriented.width, oriented.height)
        val scaled = if (largest <= maxSide) {
            oriented
        } else {
            val scale = maxSide.toFloat() / largest.toFloat()
            val out = Bitmap.createScaledBitmap(
                oriented,
                max(1, (oriented.width * scale).roundToInt()),
                max(1, (oriented.height * scale).roundToInt()),
                true,
            )
            if (out !== oriented) {
                oriented.recycle()
            }
            out
        }
        return ensureArgb8888(scaled)
    }

    private fun ensureArgb8888(bitmap: Bitmap): Bitmap {
        if (bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            ?: throw IOException("Gagal mengonversi format warna foto")
        bitmap.recycle()
        return copy
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    // Crops using normalized [0..1] coordinates inside the rotated preview frame.
    fun cropAndRotateBitmap(
        source: Bitmap,
        angleDeg: Float,
        cropRectNorm: RectF,
        maxOutputSide: Int = 1024,
    ): Bitmap {
        val w = source.width
        val h = source.height
        val rotated = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(rotated)
        canvas.drawColor(Color.WHITE)
        val matrix = Matrix().apply {
            postRotate(angleDeg, w / 2f, h / 2f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)

        val left = (cropRectNorm.left.coerceIn(0f, 0.95f) * w).roundToInt()
        val top = (cropRectNorm.top.coerceIn(0f, 0.95f) * h).roundToInt()
        val right = (cropRectNorm.right.coerceIn(cropRectNorm.left + 0.05f, 1f) * w).roundToInt()
        val bottom = (cropRectNorm.bottom.coerceIn(cropRectNorm.top + 0.05f, 1f) * h).roundToInt()
        val cropW = max(16, min(w - left, right - left))
        val cropH = max(16, min(h - top, bottom - top))
        val cropped = Bitmap.createBitmap(rotated, left, top, cropW, cropH)
        if (cropped !== rotated) {
            rotated.recycle()
        }

        val largest = max(cropped.width, cropped.height)
        if (largest <= maxOutputSide) return cropped

        val scale = maxOutputSide.toFloat() / largest.toFloat()
        val out = Bitmap.createScaledBitmap(
            cropped,
            max(16, (cropped.width * scale).roundToInt()),
            max(16, (cropped.height * scale).roundToInt()),
            true,
        )
        if (out !== cropped) {
            cropped.recycle()
        }
        return out
    }

    fun bitmapToRawImage(bitmap: Bitmap): RawImage {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return RawImage(w, h, pixels)
    }

    fun rawImageToBitmap(raw: RawImage): Bitmap {
        return Bitmap.createBitmap(raw.argb, raw.width, raw.height, Bitmap.Config.ARGB_8888)
    }

    fun compositeLineWithEraser(rawLines: Bitmap, eraserMask: Bitmap?): Bitmap {
        val out = rawLines.copy(Bitmap.Config.ARGB_8888, true)
        if (eraserMask != null) {
            val canvas = Canvas(out)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val dst = RectF(0f, 0f, out.width.toFloat(), out.height.toFloat())
            canvas.drawBitmap(eraserMask, null, dst, paint)
        }
        return out
    }

    // Converts grayscale paper/ink bitmap into alpha-ink so Blend mode works without saveLayer/Multiply.
    fun toTransparentInkBitmap(compositedLines: Bitmap): Bitmap {
        val w = compositedLines.width
        val h = compositedLines.height
        val pixels = IntArray(w * h)
        compositedLines.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val gray = pixels[i] and 0xFF
            val alpha = 255 - gray
            pixels[i] = (alpha shl 24) or 0x00141414
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
