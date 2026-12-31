package com.polauti.app.ui.project

import kotlin.math.cos
import kotlin.math.sin

data class Point2D(
    val x: Float,
    val y: Float,
)

object PatternTransformMath {
    fun screenToBitmapPixel(
        screenX: Float,
        screenY: Float,
        stageWidth: Float,
        stageHeight: Float,
        panX: Float,
        panY: Float,
        widthCm: Float,
        aspectRatio: Float,
        pxPerCm: Float,
        rotationDeg: Float,
        isMirrored: Boolean,
        bitmapWidth: Int,
        bitmapHeight: Int,
    ): Point2D {
        val safeAspect = aspectRatio.coerceAtLeast(0.05f)
        val wPx = (widthCm * pxPerCm).coerceAtLeast(1f)
        val hPx = (wPx / safeAspect).coerceAtLeast(1f)

        val cx = stageWidth / 2f + panX
        val cy = stageHeight / 2f + panY

        val dx = screenX - cx
        val dy = screenY - cy

        val rad = Math.toRadians(rotationDeg.toDouble())
        val cosT = cos(rad).toFloat()
        val sinT = sin(rad).toFloat()

        // Inverse of rotate(+rotationDeg): rotate by -rotationDeg
        val mx = dx * cosT + dy * sinT
        val my = -dx * sinT + dy * cosT

        // Inverse of scaleX(-1) is scaleX(-1)
        val ux = if (isMirrored) -mx else mx
        val uy = my

        val bx = (ux / wPx + 0.5f) * bitmapWidth.toFloat()
        val by = (uy / hPx + 0.5f) * bitmapHeight.toFloat()
        return Point2D(bx, by)
    }

    fun bitmapPixelToScreen(
        bitmapX: Float,
        bitmapY: Float,
        stageWidth: Float,
        stageHeight: Float,
        panX: Float,
        panY: Float,
        widthCm: Float,
        aspectRatio: Float,
        pxPerCm: Float,
        rotationDeg: Float,
        isMirrored: Boolean,
        bitmapWidth: Int,
        bitmapHeight: Int,
    ): Point2D {
        val safeAspect = aspectRatio.coerceAtLeast(0.05f)
        val wPx = (widthCm * pxPerCm).coerceAtLeast(1f)
        val hPx = (wPx / safeAspect).coerceAtLeast(1f)

        val ux = (bitmapX / bitmapWidth.toFloat() - 0.5f) * wPx
        val uy = (bitmapY / bitmapHeight.toFloat() - 0.5f) * hPx

        val mx = if (isMirrored) -ux else ux
        val my = uy

        val rad = Math.toRadians(rotationDeg.toDouble())
        val cosT = cos(rad).toFloat()
        val sinT = sin(rad).toFloat()

        val dx = mx * cosT - my * sinT
        val dy = mx * sinT + my * cosT

        return Point2D(
            x = stageWidth / 2f + panX + dx,
            y = stageHeight / 2f + panY + dy,
        )
    }

    fun screenBrushRadiusToBitmapPx(
        screenRadiusPx: Float,
        patternWidthPx: Float,
        bitmapWidth: Int,
    ): Float {
        if (patternWidthPx <= 1f) return screenRadiusPx
        return (screenRadiusPx / patternWidthPx) * bitmapWidth.toFloat()
    }
}
