package com.polauti.app.engine

import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object MorphologyAndBlur {
    private const val ELLIPSE_RADIUS = 8
    private const val GAUSS_RADIUS = 9
    private const val GAUSS_SIGMA = 5.0f

    // Exact chord half-widths for cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (17, 17))
    private val ellipseHalfWidths = IntArray(ELLIPSE_RADIUS * 2 + 1) { i ->
        val dy = i - ELLIPSE_RADIUS
        floor(sqrt((ELLIPSE_RADIUS * ELLIPSE_RADIUS - dy * dy).toDouble())).toInt()
    }

    private val gaussianKernel19: FloatArray = run {
        val size = GAUSS_RADIUS * 2 + 1
        val k = FloatArray(size)
        val inv = -0.5f / (GAUSS_SIGMA * GAUSS_SIGMA)
        var sum = 0f
        for (i in 0 until size) {
            val d = (i - GAUSS_RADIUS).toFloat()
            val v = exp(d * d * inv)
            k[i] = v
            sum += v
        }
        val norm = 1f / sum
        for (i in 0 until size) {
            k[i] *= norm
        }
        k
    }

    fun dilateEllipse17x17(
        src: FloatArray,
        width: Int,
        height: Int,
    ): FloatArray {
        val uniqueRadii = ellipseHalfWidths.distinct().sorted()
        val horizByRadius = HashMap<Int, FloatArray>(uniqueRadii.size)
        for (r in uniqueRadii) {
            horizByRadius[r] = if (r == 0) {
                src
            } else {
                horizontalMax(src, width, height, r)
            }
        }

        val out = FloatArray(width * height)
        for (y in 0 until height) {
            val dstRow = y * width
            for (x in 0 until width) {
                out[dstRow + x] = 0f
            }
            for (i in ellipseHalfWidths.indices) {
                val dy = i - ELLIPSE_RADIUS
                val ny = y + dy
                if (ny < 0 || ny >= height) continue
                val horiz = horizByRadius.getValue(ellipseHalfWidths[i])
                val srcRow = ny * width
                for (x in 0 until width) {
                    val v = horiz[srcRow + x]
                    if (v > out[dstRow + x]) out[dstRow + x] = v
                }
            }
        }
        return out
    }

    private fun horizontalMax(
        src: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
    ): FloatArray {
        val out = FloatArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val x0 = max(0, x - radius)
                val x1 = min(width - 1, x + radius)
                var m = src[row + x0]
                for (xx in x0 + 1..x1) {
                    val v = src[row + xx]
                    if (v > m) m = v
                }
                out[row + x] = m
            }
        }
        return out
    }

    fun gaussianBlur19x19Sigma5(
        src: FloatArray,
        width: Int,
        height: Int,
    ): FloatArray {
        val temp = FloatArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                var sum = 0f
                for (k in -GAUSS_RADIUS..GAUSS_RADIUS) {
                    val sx = reflect101(x + k, width)
                    sum += src[row + sx] * gaussianKernel19[k + GAUSS_RADIUS]
                }
                temp[row + x] = sum
            }
        }

        val out = FloatArray(width * height)
        for (y in 0 until height) {
            val dstRow = y * width
            for (x in 0 until width) {
                var sum = 0f
                for (k in -GAUSS_RADIUS..GAUSS_RADIUS) {
                    val sy = reflect101(y + k, height)
                    sum += temp[sy * width + x] * gaussianKernel19[k + GAUSS_RADIUS]
                }
                out[dstRow + x] = sum
            }
        }
        return out
    }

    fun dilate3x3U8(src: ByteArray, width: Int, height: Int): ByteArray {
        val temp = ByteArray(src.size)
        for (y in 0 until height) {
            val row = y * width
            if (width == 1) {
                temp[row] = src[row]
                continue
            }
            var l = src[row].toInt() and 0xFF
            var c = src[row + 1].toInt() and 0xFF
            temp[row] = max(l, c).toByte()
            for (x in 1 until width - 1) {
                val r = src[row + x + 1].toInt() and 0xFF
                temp[row + x] = max(c, max(l, r)).toByte()
                l = c
                c = r
            }
            temp[row + width - 1] = max(l, c).toByte()
        }
        val out = ByteArray(src.size)
        for (y in 0 until height) {
            val row = y * width
            val rowUp = if (y > 0) (y - 1) * width else row
            val rowDn = if (y + 1 < height) (y + 1) * width else row
            for (x in 0 until width) {
                val c = temp[row + x].toInt() and 0xFF
                val u = temp[rowUp + x].toInt() and 0xFF
                val d = temp[rowDn + x].toInt() and 0xFF
                out[row + x] = max(c, max(u, d)).toByte()
            }
        }
        return out
    }

    fun erode3x3U8(src: ByteArray, width: Int, height: Int): ByteArray {
        val temp = ByteArray(src.size)
        for (y in 0 until height) {
            val row = y * width
            if (width == 1) {
                temp[row] = src[row]
                continue
            }
            var l = src[row].toInt() and 0xFF
            var c = src[row + 1].toInt() and 0xFF
            temp[row] = min(l, c).toByte()
            for (x in 1 until width - 1) {
                val r = src[row + x + 1].toInt() and 0xFF
                temp[row + x] = min(c, min(l, r)).toByte()
                l = c
                c = r
            }
            temp[row + width - 1] = min(l, c).toByte()
        }
        val out = ByteArray(src.size)
        for (y in 0 until height) {
            val row = y * width
            val rowUp = if (y > 0) (y - 1) * width else row
            val rowDn = if (y + 1 < height) (y + 1) * width else row
            for (x in 0 until width) {
                val c = temp[row + x].toInt() and 0xFF
                val u = temp[rowUp + x].toInt() and 0xFF
                val d = temp[rowDn + x].toInt() and 0xFF
                out[row + x] = min(c, min(u, d)).toByte()
            }
        }
        return out
    }

    private fun reflect101(index: Int, size: Int): Int {
        if (size <= 1) return 0
        var i = index
        while (i < 0 || i >= size) {
            if (i < 0) i = -i
            if (i >= size) i = 2 * size - 2 - i
        }
        return i
    }
}
