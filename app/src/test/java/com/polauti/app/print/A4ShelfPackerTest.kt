package com.polauti.app.print

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class A4ShelfPackerTest {

    @Test
    fun packsMultipleItemsInsideSafeMarginsWithoutOverlapOrCoveringFiveCmBar() {
        val items = listOf(
            PrintSheetItem(1, 1, "Bunga A", 1.0f, 0f, 0f, 9.0f),
            PrintSheetItem(2, 2, "Burung B", 1.25f, 0f, 0f, 9.0f),
            PrintSheetItem(3, 3, "Daun C", 0.8f, 0f, 0f, 7.5f, rotationDeg = 90),
            PrintSheetItem(4, 4, "Bunga A Copy", 1.0f, 0f, 0f, 6.0f),
        )
        val packed = A4ShelfPacker.pack(items)
        assertEquals(items.size, packed.size)

        for (item in packed) {
            assertTrue("xCm >= safe margin: $item", item.xCm >= A4Spec.SAFE_MARGIN_CM - 0.01f)
            assertTrue("yCm >= safe margin: $item", item.yCm >= A4Spec.SAFE_MARGIN_CM - 0.01f)
            assertTrue(
                "right edge <= maxX: $item",
                item.xCm + item.placedWidthCm <= A4Spec.MAX_X_CM + 0.01f,
            )
            assertTrue(
                "bottom edge above 5cm verification bar: $item",
                item.yCm + item.placedHeightCm <= A4Spec.MAX_Y_CM + 0.01f,
            )
        }

        for (i in packed.indices) {
            for (j in i + 1 until packed.size) {
                val a = packed[i]
                val b = packed[j]
                val overlapX = a.xCm < b.xCm + b.placedWidthCm && a.xCm + a.placedWidthCm > b.xCm
                val overlapY = a.yCm < b.yCm + b.placedHeightCm && a.yCm + a.placedHeightCm > b.yCm
                assertFalse("Items $a and $b should not overlap", overlapX && overlapY)
            }
        }
    }

    @Test
    fun quarterTurnSwapsPlacedDimensions() {
        val item = PrintSheetItem(1, 1, "Rect", 2.0f, 1f, 1f, 10.0f, rotationDeg = 90)
        assertEquals(5.0f, item.placedWidthCm, 0.001f)
        assertEquals(10.0f, item.placedHeightCm, 0.001f)
    }

    @Test
    fun packPreservesIndividualContentMode() {
        val items = listOf(
            PrintSheetItem(1, 1, "Garis A", 1.0f, 0f, 0f, 8.0f, contentMode = PrintContentMode.LINE),
            PrintSheetItem(2, 2, "Warna B", 1.0f, 0f, 0f, 8.0f, contentMode = PrintContentMode.ORIGINAL),
        )
        val packed = A4ShelfPacker.pack(items)
        assertEquals(PrintContentMode.LINE, packed[0].contentMode)
        assertEquals(PrintContentMode.ORIGINAL, packed[1].contentMode)
    }
}
