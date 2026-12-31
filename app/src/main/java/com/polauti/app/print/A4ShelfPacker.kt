package com.polauti.app.print

import kotlin.math.max

object A4ShelfPacker {
    fun pack(items: List<PrintSheetItem>): List<PrintSheetItem> {
        if (items.isEmpty()) return emptyList()

        val minX = A4Spec.SAFE_MARGIN_CM
        val maxX = A4Spec.MAX_X_CM
        val minY = A4Spec.SAFE_MARGIN_CM
        val maxY = A4Spec.MAX_Y_CM
        val gap = A4Spec.ITEM_GAP_CM

        var curX = minX
        var curY = minY
        var rowHeight = 0f

        return items.map { item ->
            val maxAllowedW = (maxX - minX).coerceAtLeast(1f)
            val maxAllowedH = (maxY - minY).coerceAtLeast(1f)
            val w = item.placedWidthCm.coerceAtMost(maxAllowedW)
            val h = item.placedHeightCm.coerceAtMost(maxAllowedH)

            if (curX + w > maxX && curX > minX) {
                curX = minX
                curY += rowHeight + gap
                rowHeight = 0f
            }

            val placedX = curX.coerceIn(minX, (maxX - w).coerceAtLeast(minX))
            val placedY = curY.coerceIn(minY, (maxY - h).coerceAtLeast(minY))

            curX = placedX + w + gap
            rowHeight = max(rowHeight, h)

            item.copy(xCm = placedX, yCm = placedY)
        }
    }
}
