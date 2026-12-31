package com.polauti.app.engine

import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

object CielabClahe {
    private const val TILE_X = 8
    private const val TILE_Y = 8
    private const val HIST_SIZE = 256
    private const val INV_XN = 1f / 0.950456f
    private const val INV_ZN = 1f / 1.088754f
    private const val DELTA = 6f / 29f
    private const val DELTA_CUBED = DELTA * DELTA * DELTA
    private const val KAPPA = 1f / (3f * DELTA * DELTA)
    private const val OFFSET = 4f / 29f

    private val srgbToLinear = FloatArray(256) { i ->
        val c = i / 255f
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    }

    private fun linearToSrgb(c: Float): Int {
        val clamped = c.coerceIn(0f, 1f)
        val srgb = if (clamped <= 0.0031308f) {
            clamped * 12.92f
        } else {
            1.055f * clamped.pow(1f / 2.4f) - 0.055f
        }
        return (srgb * 255f + 0.5f).toInt().coerceIn(0, 255)
    }

    private fun labF(t: Float): Float {
        return if (t > DELTA_CUBED) cbrt(t) else KAPPA * t + OFFSET
    }

    private fun labFInv(t: Float): Float {
        return if (t > DELTA) t * t * t else 3f * DELTA * DELTA * (t - OFFSET)
    }

    fun enhancePastel(
        src: RawImage,
        clipLimit: Float = 2.0f,
        chromaBoost: Float = 1.25f,
    ): RawImage {
        val w = src.width
        val h = src.height
        val count = w * h

        val lU8 = IntArray(count)
        val aU8 = FloatArray(count)
        val bU8 = FloatArray(count)

        for (i in 0 until count) {
            val c = src.argb[i]
            val r = srgbToLinear[(c ushr 16) and 0xFF]
            val g = srgbToLinear[(c ushr 8) and 0xFF]
            val b = srgbToLinear[c and 0xFF]

            val x = (0.4124564f * r + 0.3575761f * g + 0.1804375f * b) * INV_XN
            val y = 0.2126729f * r + 0.7151522f * g + 0.0721750f * b
            val z = (0.0193339f * r + 0.1191920f * g + 0.9503041f * b) * INV_ZN

            val fx = labF(x)
            val fy = labF(y)
            val fz = labF(z)

            val l = (116f * fy - 16f).coerceIn(0f, 100f)
            val a = 500f * (fx - fy)
            val bb = 200f * (fy - fz)

            lU8[i] = (l * 2.55f + 0.5f).toInt().coerceIn(0, 255)
            aU8[i] = (a + 128f).coerceIn(0f, 255f)
            bU8[i] = (bb + 128f).coerceIn(0f, 255f)
        }

        val lEnhanced = applyClahe(lU8, w, h, clipLimit)
        val out = IntArray(count)

        for (i in 0 until count) {
            val l = lEnhanced[i] * (100f / 255f)
            val a = (128f + (aU8[i] - 128f) * chromaBoost).coerceIn(0f, 255f) - 128f
            val bb = (128f + (bU8[i] - 128f) * chromaBoost).coerceIn(0f, 255f) - 128f

            val fy = (l + 16f) / 116f
            val fx = fy + a / 500f
            val fz = fy - bb / 200f

            val x = 0.950456f * labFInv(fx)
            val y = labFInv(fy)
            val z = 1.088754f * labFInv(fz)

            val rLin = 3.2404542f * x - 1.5371385f * y - 0.4985314f * z
            val gLin = -0.9692660f * x + 1.8760108f * y + 0.0415560f * z
            val bLin = 0.0556434f * x - 0.2040259f * y + 1.0572252f * z

            val r = linearToSrgb(rLin)
            val g = linearToSrgb(gLin)
            val b = linearToSrgb(bLin)
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return RawImage(w, h, out)
    }

    private fun applyClahe(
        lChannel: IntArray,
        w: Int,
        h: Int,
        clipLimit: Float,
    ): IntArray {
        val tilesX = min(TILE_X, max(1, w))
        val tilesY = min(TILE_Y, max(1, h))
        val luts = Array(tilesY) { Array(tilesX) { IntArray(HIST_SIZE) } }
        val hist = IntArray(HIST_SIZE)

        for (ty in 0 until tilesY) {
            val y0 = ty * h / tilesY
            val y1 = (ty + 1) * h / tilesY
            for (tx in 0 until tilesX) {
                val x0 = tx * w / tilesX
                val x1 = (tx + 1) * w / tilesX
                hist.fill(0)
                var total = 0
                for (y in y0 until y1) {
                    val row = y * w
                    for (x in x0 until x1) {
                        hist[lChannel[row + x]]++
                        total++
                    }
                }
                if (total <= 0) continue

                val limit = max(1, ((clipLimit * total) / HIST_SIZE).roundToInt())
                var excess = 0
                for (bin in 0 until HIST_SIZE) {
                    if (hist[bin] > limit) {
                        excess += hist[bin] - limit
                        hist[bin] = limit
                    }
                }
                val bonus = excess / HIST_SIZE
                val remainder = excess % HIST_SIZE
                for (bin in 0 until HIST_SIZE) {
                    hist[bin] += bonus
                }
                if (remainder > 0) {
                    val step = max(1, HIST_SIZE / remainder)
                    var left = remainder
                    var bin = 0
                    while (left > 0 && bin < HIST_SIZE) {
                        hist[bin]++
                        left--
                        bin += step
                    }
                    bin = 0
                    while (left > 0) {
                        hist[bin % HIST_SIZE]++
                        left--
                        bin++
                    }
                }

                val lut = luts[ty][tx]
                val scale = 255f / total.toFloat()
                var cdf = 0
                for (bin in 0 until HIST_SIZE) {
                    cdf += hist[bin]
                    lut[bin] = (cdf * scale + 0.5f).toInt().coerceIn(0, 255)
                }
            }
        }

        val out = IntArray(w * h)
        val tileWf = w.toFloat() / tilesX.toFloat()
        val tileHf = h.toFloat() / tilesY.toFloat()

        for (y in 0 until h) {
            val fy = (y + 0.5f) / tileHf - 0.5f
            val ty0 = fy.toInt().let { if (fy < 0f) 0 else it }.coerceIn(0, tilesY - 1)
            val ty1 = (ty0 + 1).coerceIn(0, tilesY - 1)
            val wy = (fy - ty0).coerceIn(0f, 1f)
            val wyInv = 1f - wy
            val row = y * w

            for (x in 0 until w) {
                val fx = (x + 0.5f) / tileWf - 0.5f
                val tx0 = fx.toInt().let { if (fx < 0f) 0 else it }.coerceIn(0, tilesX - 1)
                val tx1 = (tx0 + 1).coerceIn(0, tilesX - 1)
                val wx = (fx - tx0).coerceIn(0f, 1f)
                val wxInv = 1f - wx

                val v = lChannel[row + x]
                val top = luts[ty0][tx0][v] * wxInv + luts[ty0][tx1][v] * wx
                val bot = luts[ty1][tx0][v] * wxInv + luts[ty1][tx1][v] * wx
                out[row + x] = (top * wyInv + bot * wy + 0.5f).toInt().coerceIn(0, 255)
            }
        }
        return out
    }
}
