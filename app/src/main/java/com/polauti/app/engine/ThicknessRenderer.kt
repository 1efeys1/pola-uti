package com.polauti.app.engine

import kotlin.math.pow

object ThicknessRenderer {
    private data class Params(
        val lo: Float,
        val hi: Float,
        val gamma: Float,
    )

    private val paramsByLevel = arrayOf(
        Params(lo = 0.11f, hi = 0.54f, gamma = 0.92f),
        Params(lo = 0.085f, hi = 0.49f, gamma = 0.85f),
        Params(lo = 0.06f, hi = 0.45f, gamma = 0.78f),
        Params(lo = 0.05f, hi = 0.40f, gamma = 0.72f),
        Params(lo = 0.045f, hi = 0.36f, gamma = 0.66f),
    )

    private val lutsByLevel: Array<IntArray> = Array(paramsByLevel.size) { idx ->
        val p = paramsByLevel[idx]
        val invRange = 1f / (p.hi - p.lo)
        IntArray(256) { v ->
            val ink = v / 255f
            val s = ((ink - p.lo) * invRange).coerceIn(0f, 1f)
            val gray = ((1f - s.pow(p.gamma)) * 255f).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
        }
    }

    fun render(inkMap: InkMap, thickness: Int): RawImage {
        val level = thickness.coerceIn(1, 5)
        val w = inkMap.width
        val h = inkMap.height
        val lut = lutsByLevel[level - 1]

        val source = when (level) {
            1 -> {
                val eroded = MorphologyAndBlur.erode3x3U8(inkMap.inkU8, w, h)
                val blended = ByteArray(inkMap.inkU8.size)
                for (i in blended.indices) {
                    val e = eroded[i].toInt() and 0xFF
                    val o = inkMap.inkU8[i].toInt() and 0xFF
                    blended[i] = ((e * 55 + o * 45) / 100).toByte()
                }
                blended
            }
            4 -> MorphologyAndBlur.dilate3x3U8(inkMap.inkU8, w, h)
            5 -> {
                val first = MorphologyAndBlur.dilate3x3U8(inkMap.inkU8, w, h)
                MorphologyAndBlur.dilate3x3U8(first, w, h)
            }
            else -> inkMap.inkU8
        }

        val argb = IntArray(source.size)
        for (i in source.indices) {
            argb[i] = lut[source[i].toInt() and 0xFF]
        }
        return RawImage(w, h, argb)
    }

    fun labelFor(thickness: Int): String = when (thickness.coerceIn(1, 5)) {
        1 -> "Sangat Tipis"
        2 -> "Tipis"
        3 -> "Sedang"
        4 -> "Tebal"
        else -> "Sangat Tebal"
    }
}
