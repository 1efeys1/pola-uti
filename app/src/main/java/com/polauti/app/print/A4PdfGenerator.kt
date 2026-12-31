package com.polauti.app.print

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

object A4PdfGenerator {
    fun generate(
        items: List<PrintSheetItem>,
        loadLineBitmap: (projectId: Long) -> Bitmap?,
    ): ByteArray {
        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(A4Spec.WIDTH_PT, A4Spec.HEIGHT_PT, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            for (item in items) {
                val bmp = loadLineBitmap(item.projectId) ?: continue
                val drawW = item.widthCm * A4Spec.PT_PER_CM
                val drawH = item.unrotatedHeightCm * A4Spec.PT_PER_CM
                val centerX = (item.xCm + item.placedWidthCm / 2f) * A4Spec.PT_PER_CM
                val centerY = (item.yCm + item.placedHeightCm / 2f) * A4Spec.PT_PER_CM

                val matrix = Matrix().apply {
                    postTranslate(-bmp.width / 2f, -bmp.height / 2f)
                    val sx = drawW / bmp.width.toFloat()
                    val sy = drawH / bmp.height.toFloat()
                    postScale(if (item.isMirrored) -sx else sx, sy)
                    postRotate(item.rotationDeg.toFloat())
                    postTranslate(centerX, centerY)
                }
                canvas.drawBitmap(bmp, matrix, imagePaint)
            }

            drawVerificationBar(canvas)
            doc.finishPage(page)

            val out = ByteArrayOutputStream()
            doc.writeTo(out)
            return out.toByteArray()
        } finally {
            doc.close()
        }
    }

    // Physical 5.0 cm verification rule in exact PDF points (72 pt/inch).
    private fun drawVerificationBar(canvas: android.graphics.Canvas) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val startX = A4Spec.SAFE_MARGIN_CM * A4Spec.PT_PER_CM
        val endX = startX + A4Spec.FIVE_CM_PT
        val baseY = (A4Spec.HEIGHT_CM - 1.15f) * A4Spec.PT_PER_CM
        val tickHalf = 0.15f * A4Spec.PT_PER_CM

        canvas.drawLine(startX, baseY, endX, baseY, linePaint)
        canvas.drawLine(startX, baseY - tickHalf, startX, baseY + tickHalf, linePaint)
        canvas.drawLine(endX, baseY - tickHalf, endX, baseY + tickHalf, linePaint)
        canvas.drawText(
            "Garis cek 5 cm (ukur dengan penggaris — pastikan tercetak tepat 5,0 cm)",
            startX,
            baseY + tickHalf + 10.5f,
            textPaint,
        )
    }
}
