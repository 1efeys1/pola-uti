package com.polauti.app.engine

import kotlin.math.abs
import kotlin.math.exp

object BilateralFilter {
    private const val RADIUS = 3
    private const val DIAMETER = RADIUS * 2 + 1

    fun filter7x7(
        src: RawImage,
        sigmaColor: Float = 35f,
        sigmaSpace: Float = 35f,
    ): RawImage {
        val w = src.width
        val h = src.height
        val srcPixels = src.argb
        val out = IntArray(w * h)

        val spaceInv = -0.5f / (sigmaSpace * sigmaSpace)
        val colorInv = -0.5f / (sigmaColor * sigmaColor)

        val spatialW = FloatArray(DIAMETER * DIAMETER)
        var k = 0
        for (dy in -RADIUS..RADIUS) {
            for (dx in -RADIUS..RADIUS) {
                spatialW[k++] = exp((dx * dx + dy * dy) * spaceInv)
            }
        }

        // OpenCV bilateralFilter(CV_8UC3) uses L1 channel sum |dr|+|dg|+|db| in [0..765]
        val colorLut = FloatArray(769) { dist ->
            exp((dist * dist) * colorInv)
        }

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val center = srcPixels[rowOffset + x]
                val cr = (center ushr 16) and 0xFF
                val cg = (center ushr 8) and 0xFF
                val cb = center and 0xFF

                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var sumW = 0f
                var sIdx = 0

                for (dy in -RADIUS..RADIUS) {
                    val ny = (y + dy).coerceIn(0, h - 1)
                    val nRow = ny * w
                    for (dx in -RADIUS..RADIUS) {
                        val nx = (x + dx).coerceIn(0, w - 1)
                        val p = srcPixels[nRow + nx]
                        val pr = (p ushr 16) and 0xFF
                        val pg = (p ushr 8) and 0xFF
                        val pb = p and 0xFF

                        val dist = abs(pr - cr) + abs(pg - cg) + abs(pb - cb)
                        val weight = spatialW[sIdx++] * colorLut[dist]
                        sumR += pr * weight
                        sumG += pg * weight
                        sumB += pb * weight
                        sumW += weight
                    }
                }

                val invW = 1f / sumW
                val r = (sumR * invW + 0.5f).toInt().coerceIn(0, 255)
                val g = (sumG * invW + 0.5f).toInt().coerceIn(0, 255)
                val b = (sumB * invW + 0.5f).toInt().coerceIn(0, 255)
                out[rowOffset + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return RawImage(w, h, out)
    }
}
