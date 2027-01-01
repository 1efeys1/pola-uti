package com.polauti.app.print

enum class PrintContentMode { LINE, ORIGINAL }

object A4Spec {
    const val WIDTH_CM = 21.0f
    const val HEIGHT_CM = 29.7f
    const val SAFE_MARGIN_CM = 1.0f
    const val BOTTOM_RESERVED_CM = 2.0f
    const val ITEM_GAP_CM = 0.6f
    const val PT_PER_CM = 72f / 2.54f
    const val FIVE_CM_PT = 5f * PT_PER_CM
    const val WIDTH_PT = 595
    const val HEIGHT_PT = 842
    const val MIN_ITEM_WIDTH_CM = 3.0f
    const val MAX_ITEM_WIDTH_CM = 19.0f
    const val MAX_X_CM = WIDTH_CM - SAFE_MARGIN_CM
    const val MAX_Y_CM = HEIGHT_CM - BOTTOM_RESERVED_CM
}

data class PrintSheetItem(
    val uid: Long,
    val projectId: Long,
    val title: String,
    val aspectRatio: Float,
    val xCm: Float,
    val yCm: Float,
    val widthCm: Float,
    val rotationDeg: Int = 0,
    val isMirrored: Boolean = false,
    val contentMode: PrintContentMode = PrintContentMode.LINE,
) {
    private val safeAspect: Float get() = aspectRatio.coerceAtLeast(0.1f)
    val unrotatedHeightCm: Float get() = widthCm / safeAspect
    private val isQuarterTurn: Boolean get() = ((rotationDeg % 180) + 180) % 180 != 0
    val placedWidthCm: Float get() = if (isQuarterTurn) unrotatedHeightCm else widthCm
    val placedHeightCm: Float get() = if (isQuarterTurn) widthCm else unrotatedHeightCm
}
