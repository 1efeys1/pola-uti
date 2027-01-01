package com.polauti.app.ui.project

import com.polauti.app.data.ProjectLayersStore
import com.polauti.app.data.StoredProjectLayers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternLayersTest {

    @Test
    fun unboundedCoordinatesRoundTripOutsideMotifBox() {
        val outsidePoints = listOf(
            Point2D(-420f, -310f),
            Point2D(1650f, 1420f),
            Point2D(-80f, 1180f),
        )
        for (original in outsidePoints) {
            val screen = PatternTransformMath.bitmapPixelToScreen(
                bitmapX = original.x,
                bitmapY = original.y,
                stageWidth = 1280f,
                stageHeight = 800f,
                panX = 145f,
                panY = -92f,
                widthCm = 11.5f,
                aspectRatio = 800f / 600f,
                pxPerCm = 62f,
                rotationDeg = 37f,
                isMirrored = true,
                bitmapWidth = 800,
                bitmapHeight = 600,
            )
            val back = PatternTransformMath.screenToBitmapPixel(
                screenX = screen.x,
                screenY = screen.y,
                stageWidth = 1280f,
                stageHeight = 800f,
                panX = 145f,
                panY = -92f,
                widthCm = 11.5f,
                aspectRatio = 800f / 600f,
                pxPerCm = 62f,
                rotationDeg = 37f,
                isMirrored = true,
                bitmapWidth = 800,
                bitmapHeight = 600,
            )
            assertEquals(original.x, back.x, 0.05f)
            assertEquals(original.y, back.y, 0.05f)
        }
    }

    @Test
    fun exportBoundsExpandForVisibleDrawStrokesOnly() {
        val layers = listOf(
            DrawingLayer(
                id = DrawingLayer.BASE_LAYER_ID,
                name = "Layer Dasar",
                isBase = true,
                isVisible = true,
            ),
            DrawingLayer(
                id = "layer_1",
                name = "Layer 1",
                isBase = false,
                isVisible = true,
                strokes = listOf(
                    ManualStroke(
                        isDrawInk = true,
                        radiusBasePx = 6f,
                        points = listOf(Point2D(-250f, 100f), Point2D(800f, 450f)),
                    ),
                    ManualStroke(
                        isDrawInk = false,
                        radiusBasePx = 40f,
                        points = listOf(Point2D(-2000f, -2000f), Point2D(3000f, 3000f)),
                    ),
                ),
            ),
            DrawingLayer(
                id = "layer_hidden",
                name = "Tersembunyi",
                isBase = false,
                isVisible = false,
                strokes = listOf(
                    ManualStroke(
                        isDrawInk = true,
                        radiusBasePx = 10f,
                        points = listOf(Point2D(5000f, 5000f)),
                    ),
                ),
            ),
        )

        val bounds = PatternLayerRasterizer.computeExportBounds(500, 500, layers)
        assertEquals(-260f, bounds.left, 0.01f)
        assertEquals(0f, bounds.top, 0.01f)
        assertEquals(810f, bounds.right, 0.01f)
        assertEquals(500f, bounds.bottom, 0.01f)
    }

    @Test
    fun projectLayersJsonRoundTripsUnboundedStrokesAndLayerOrder() {
        val original = StoredProjectLayers(
            layers = listOf(
                DrawingLayer(
                    id = DrawingLayer.BASE_LAYER_ID,
                    name = "Layer Dasar",
                    isBase = true,
                    isVisible = true,
                ),
                DrawingLayer(
                    id = "layer_1",
                    name = "Sketsa Daun",
                    isBase = false,
                    isVisible = false,
                    strokes = listOf(
                        ManualStroke(
                            isDrawInk = true,
                            radiusBasePx = 4.5f,
                            points = listOf(Point2D(-312.5f, 88.25f), Point2D(910.0f, -140.75f)),
                        ),
                    ),
                ),
                DrawingLayer(
                    id = "layer_2",
                    name = "Detail Bunga",
                    isBase = false,
                    isVisible = true,
                    strokes = listOf(
                        ManualStroke(
                            isDrawInk = false,
                            radiusBasePx = 18.0f,
                            points = listOf(Point2D(120f, 240f)),
                        ),
                    ),
                ),
            ),
            activeLayerId = "layer_2",
            nextLayerNumber = 3,
            lineWidthScale = 2.15f,
        )

        val json = ProjectLayersStore.serializeJson(original)
        val restored = ProjectLayersStore.deserializeJson(json)
        assertNotNull(restored)
        restored!!
        assertEquals("layer_2", restored.activeLayerId)
        assertEquals(3, restored.nextLayerNumber)
        assertEquals(2.15f, restored.lineWidthScale, 0.001f)
        assertEquals(3, restored.layers.size)
        assertTrue(restored.layers[0].isBase)
        assertEquals("Sketsa Daun", restored.layers[1].name)
        assertFalse(restored.layers[1].isVisible)
        assertEquals(-312.5f, restored.layers[1].strokes[0].points[0].x, 0.01f)
        assertEquals(-140.75f, restored.layers[1].strokes[0].points[1].y, 0.01f)
        assertEquals("Detail Bunga", restored.layers[2].name)
        assertFalse(restored.layers[2].strokes[0].isDrawInk)
    }
}
