package com.polauti.app.engine

class RawImage(
    val width: Int,
    val height: Int,
    val argb: IntArray,
) {
    init {
        require(width > 0 && height > 0) { "Image dimensions must be positive" }
        require(argb.size == width * height) { "argb length must match width * height" }
    }
}

class InkMap(
    val width: Int,
    val height: Int,
    val inkU8: ByteArray,
) {
    init {
        require(width > 0 && height > 0) { "InkMap dimensions must be positive" }
        require(inkU8.size == width * height) { "inkU8 length must match width * height" }
    }
}

interface PatternConverter {
    suspend fun extractInkMap(croppedImage: RawImage): InkMap
    fun renderLines(inkMap: InkMap, thickness: Int = 3): RawImage
}
