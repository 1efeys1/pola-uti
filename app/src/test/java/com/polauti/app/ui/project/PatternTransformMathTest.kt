package com.polauti.app.ui.project

import org.junit.Assert.assertEquals
import org.junit.Test

class PatternTransformMathTest {

    @Test
    fun roundTripForwardAndInverseAcrossRotationsMirrorsAndPan() {
        val stageW = 1280f
        val stageH = 800f
        val pxPerCm = 62f
        val widthCm = 13.5f
        val aspectRatio = 1.25f
        val bmpW = 1000
        val bmpH = 800

        val testPoints = listOf(
            Point2D(0f, 0f),
            Point2D(250f, 180f),
            Point2D(500f, 400f),
            Point2D(830f, 640f),
            Point2D(999f, 799f),
        )
        val rotations = listOf(0f, 37f, -125f, 180f)
        val mirrors = listOf(false, true)
        val pans = listOf(Point2D(0f, 0f), Point2D(142f, -88f), Point2D(-210f, 130f))

        for (rot in rotations) {
            for (mirror in mirrors) {
                for (pan in pans) {
                    for (pt in testPoints) {
                        val screen = PatternTransformMath.bitmapPixelToScreen(
                            bitmapX = pt.x,
                            bitmapY = pt.y,
                            stageWidth = stageW,
                            stageHeight = stageH,
                            panX = pan.x,
                            panY = pan.y,
                            widthCm = widthCm,
                            aspectRatio = aspectRatio,
                            pxPerCm = pxPerCm,
                            rotationDeg = rot,
                            isMirrored = mirror,
                            bitmapWidth = bmpW,
                            bitmapHeight = bmpH,
                        )
                        val back = PatternTransformMath.screenToBitmapPixel(
                            screenX = screen.x,
                            screenY = screen.y,
                            stageWidth = stageW,
                            stageHeight = stageH,
                            panX = pan.x,
                            panY = pan.y,
                            widthCm = widthCm,
                            aspectRatio = aspectRatio,
                            pxPerCm = pxPerCm,
                            rotationDeg = rot,
                            isMirrored = mirror,
                            bitmapWidth = bmpW,
                            bitmapHeight = bmpH,
                        )
                        assertEquals("rot=$rot mirror=$mirror pan=$pan x", pt.x, back.x, 0.01f)
                        assertEquals("rot=$rot mirror=$mirror pan=$pan y", pt.y, back.y, 0.01f)
                    }
                }
            }
        }
    }

    @Test
    fun brushRadiusScalesProportionallyWithZoom() {
        val r = PatternTransformMath.screenBrushRadiusToBitmapPx(
            screenRadiusPx = 25f,
            patternWidthPx = 500f,
            bitmapWidth = 1000,
        )
        assertEquals(50f, r, 0.001f)
    }
}
