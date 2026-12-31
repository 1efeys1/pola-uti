package com.polauti.app.engine

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

class PaddedRgb(
    val width: Int,
    val height: Int,
    val nchw: FloatArray,
)

object ImageScaling {
    fun resizeAreaMaxSide(src: RawImage, maxSide: Int = 384): RawImage {
        val largest = max(src.width, src.height)
        if (largest <= maxSide) return src

        val scale = maxSide.toDouble() / largest.toDouble()
        val dstW = max(1, (src.width * scale).toInt())
        val dstH = max(1, (src.height * scale).toInt())
        val out = IntArray(dstW * dstH)

        val scaleX = src.width.toDouble() / dstW.toDouble()
        val scaleY = src.height.toDouble() / dstH.toDouble()

        for (dy in 0 until dstH) {
            val sy0 = dy * scaleY
            val sy1 = (dy + 1) * scaleY
            val iy0 = max(0, floor(sy0).toInt())
            val iy1 = min(src.height, ceil(sy1).toInt())
            val rowOffset = dy * dstW

            for (dx in 0 until dstW) {
                val sx0 = dx * scaleX
                val sx1 = (dx + 1) * scaleX
                val ix0 = max(0, floor(sx0).toInt())
                val ix1 = min(src.width, ceil(sx1).toInt())

                var rSum = 0.0
                var gSum = 0.0
                var bSum = 0.0
                var wSum = 0.0

                for (sy in iy0 until iy1) {
                    val wy = min(sy1, sy + 1.0) - max(sy0, sy.toDouble())
                    if (wy <= 0.0) continue
                    val srcRow = sy * src.width
                    for (sx in ix0 until ix1) {
                        val wx = min(sx1, sx + 1.0) - max(sx0, sx.toDouble())
                        val w = wx * wy
                        if (w <= 0.0) continue
                        val c = src.argb[srcRow + sx]
                        rSum += ((c ushr 16) and 0xFF) * w
                        gSum += ((c ushr 8) and 0xFF) * w
                        bSum += (c and 0xFF) * w
                        wSum += w
                    }
                }

                val invW = if (wSum > 0.0) 1.0 / wSum else 1.0
                val r = (rSum * invW + 0.5).toInt().coerceIn(0, 255)
                val g = (gSum * invW + 0.5).toInt().coerceIn(0, 255)
                val b = (bSum * invW + 0.5).toInt().coerceIn(0, 255)
                out[rowOffset + dx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return RawImage(dstW, dstH, out)
    }

    fun toPaddedNchw(
        src: RawImage,
        normalizeImageNet: Boolean,
    ): PaddedRgb {
        val h = src.height
        val w = src.width
        val pH = ((h + 7) / 8) * 8
        val pW = ((w + 7) / 8) * 8
        val planeSize = pH * pW
        val tensor = FloatArray(3 * planeSize)

        val inv255 = 1f / 255f
        val meanR = 0.485f
        val meanG = 0.456f
        val meanB = 0.406f
        val invStdR = 1f / 0.229f
        val invStdG = 1f / 0.224f
        val invStdB = 1f / 0.225f

        for (y in 0 until pH) {
            val sy = min(y, h - 1)
            val srcRow = sy * w
            val dstRow = y * pW
            for (x in 0 until pW) {
                val sx = min(x, w - 1)
                val c = src.argb[srcRow + sx]
                val r01 = ((c ushr 16) and 0xFF) * inv255
                val g01 = ((c ushr 8) and 0xFF) * inv255
                val b01 = (c and 0xFF) * inv255
                val idx = dstRow + x
                if (normalizeImageNet) {
                    tensor[idx] = (r01 - meanR) * invStdR
                    tensor[planeSize + idx] = (g01 - meanG) * invStdG
                    tensor[2 * planeSize + idx] = (b01 - meanB) * invStdB
                } else {
                    tensor[idx] = r01
                    tensor[planeSize + idx] = g01
                    tensor[2 * planeSize + idx] = b01
                }
            }
        }
        return PaddedRgb(pW, pH, tensor)
    }

    fun resizeBicubicFloat(
        src: FloatArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int,
    ): FloatArray {
        if (srcW == dstW && srcH == dstH) return src.copyOf()

        val temp = FloatArray(dstW * srcH)
        val xIdx = IntArray(dstW * 4)
        val xWt = FloatArray(dstW * 4)
        precomputeCubicWeights(srcW, dstW, xIdx, xWt)

        for (y in 0 until srcH) {
            val sRow = y * srcW
            val dRow = y * dstW
            for (dx in 0 until dstW) {
                val base = dx shl 2
                temp[dRow + dx] =
                    src[sRow + xIdx[base]] * xWt[base] +
                    src[sRow + xIdx[base + 1]] * xWt[base + 1] +
                    src[sRow + xIdx[base + 2]] * xWt[base + 2] +
                    src[sRow + xIdx[base + 3]] * xWt[base + 3]
            }
        }

        val dst = FloatArray(dstW * dstH)
        val yIdx = IntArray(dstH * 4)
        val yWt = FloatArray(dstH * 4)
        precomputeCubicWeights(srcH, dstH, yIdx, yWt)

        for (dy in 0 until dstH) {
            val base = dy shl 2
            val r0 = yIdx[base] * dstW
            val r1 = yIdx[base + 1] * dstW
            val r2 = yIdx[base + 2] * dstW
            val r3 = yIdx[base + 3] * dstW
            val w0 = yWt[base]
            val w1 = yWt[base + 1]
            val w2 = yWt[base + 2]
            val w3 = yWt[base + 3]
            val dRow = dy * dstW
            for (x in 0 until dstW) {
                dst[dRow + x] =
                    temp[r0 + x] * w0 +
                    temp[r1 + x] * w1 +
                    temp[r2 + x] * w2 +
                    temp[r3 + x] * w3
            }
        }
        return dst
    }

    // Matches OpenCV INTER_CUBIC (Catmull-Rom spline with a = -0.75)
    private fun precomputeCubicWeights(
        srcSize: Int,
        dstSize: Int,
        indicesOut: IntArray,
        weightsOut: FloatArray,
    ) {
        val a = -0.75f
        val scale = srcSize.toFloat() / dstSize.toFloat()
        val maxIdx = srcSize - 1
        for (i in 0 until dstSize) {
            val fx = (i + 0.5f) * scale - 0.5f
            val sx = floor(fx).toInt()
            val t = fx - sx

            val w0 = ((a * (t + 1f) - 5f * a) * (t + 1f) + 8f * a) * (t + 1f) - 4f * a
            val w1 = ((a + 2f) * t - (a + 3f)) * t * t + 1f
            val w2 = ((a + 2f) * (1f - t) - (a + 3f)) * (1f - t) * (1f - t) + 1f
            val w3 = 1f - w0 - w1 - w2

            val base = i shl 2
            indicesOut[base] = (sx - 1).coerceIn(0, maxIdx)
            indicesOut[base + 1] = sx.coerceIn(0, maxIdx)
            indicesOut[base + 2] = (sx + 1).coerceIn(0, maxIdx)
            indicesOut[base + 3] = (sx + 2).coerceIn(0, maxIdx)

            weightsOut[base] = w0
            weightsOut[base + 1] = w1
            weightsOut[base + 2] = w2
            weightsOut[base + 3] = w3
        }
    }
}
