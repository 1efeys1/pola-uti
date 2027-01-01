package com.polauti.app.ui.project

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ManualStroke(
    val isDrawInk: Boolean,
    val radiusBasePx: Float,
    val points: List<Point2D>,
) {
    val cachedPath: Path by lazy(LazyThreadSafetyMode.NONE) {
        buildSmoothStrokePath(points)
    }
}

fun buildSmoothStrokePath(points: List<Point2D>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    val first = points[0]
    path.moveTo(first.x, first.y)
    if (points.size == 1) {
        path.lineTo(first.x, first.y)
        return path
    }
    for (i in 0 until points.lastIndex) {
        val curr = points[i]
        val next = points[i + 1]
        path.quadTo(curr.x, curr.y, (curr.x + next.x) * 0.5f, (curr.y + next.y) * 0.5f)
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    return path
}

data class DrawingLayer(
    val id: String,
    val name: String,
    val isBase: Boolean,
    val isVisible: Boolean = true,
    val strokes: List<ManualStroke> = emptyList(),
) {
    val hasEraseStrokes: Boolean
        get() = strokes.any { !it.isDrawInk }

    companion object {
        const val BASE_LAYER_ID = "base"

        fun defaultLayers(): List<DrawingLayer> = listOf(
            DrawingLayer(id = BASE_LAYER_ID, name = "Layer Dasar", isBase = true, isVisible = true),
            DrawingLayer(id = "layer_1", name = "Layer 1", isBase = false, isVisible = true),
        )
    }
}

data class ExportBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

data class ExportedLineResult(
    val bitmap: Bitmap,
    val widthScaleRatio: Float,
)

object PatternLayerRasterizer {
    fun computeExportBounds(
        baseWidth: Int,
        baseHeight: Int,
        layers: List<DrawingLayer>,
    ): ExportBounds {
        val baseVisible = layers.any { it.isBase && it.isVisible }
        var minX = if (baseVisible) 0f else Float.POSITIVE_INFINITY
        var minY = if (baseVisible) 0f else Float.POSITIVE_INFINITY
        var maxX = if (baseVisible) baseWidth.toFloat() else Float.NEGATIVE_INFINITY
        var maxY = if (baseVisible) baseHeight.toFloat() else Float.NEGATIVE_INFINITY

        for (layer in layers) {
            if (!layer.isVisible) continue
            for (stroke in layer.strokes) {
                // Erase strokes in empty canvas space must not inflate exported bounds.
                if (!stroke.isDrawInk || stroke.points.isEmpty()) continue
                val pad = stroke.radiusBasePx + 4f
                for (pt in stroke.points) {
                    minX = min(minX, pt.x - pad)
                    minY = min(minY, pt.y - pad)
                    maxX = max(maxX, pt.x + pad)
                    maxY = max(maxY, pt.y + pad)
                }
            }
        }

        if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) {
            minX = 0f
            minY = 0f
            maxX = baseWidth.toFloat()
            maxY = baseHeight.toFloat()
        }

        if (maxX - minX < 16f) {
            val midX = (minX + maxX) * 0.5f
            minX = midX - 8f
            maxX = midX + 8f
        }
        if (maxY - minY < 16f) {
            val midY = (minY + maxY) * 0.5f
            minY = midY - 8f
            maxY = midY + 8f
        }
        return ExportBounds(minX, minY, maxX, maxY)
    }

    fun drawStrokeListOnCanvas(
        canvas: Canvas,
        strokes: List<ManualStroke>,
        activeStroke: ManualStroke?,
        drawStrokePaint: Paint,
        drawFillPaint: Paint,
        clearStrokePaint: Paint,
        clearFillPaint: Paint,
    ) {
        for (i in strokes.indices) {
            drawSingleStroke(
                canvas = canvas,
                stroke = strokes[i],
                drawStrokePaint = drawStrokePaint,
                drawFillPaint = drawFillPaint,
                clearStrokePaint = clearStrokePaint,
                clearFillPaint = clearFillPaint,
            )
        }
        if (activeStroke != null) {
            drawSingleStroke(
                canvas = canvas,
                stroke = activeStroke,
                drawStrokePaint = drawStrokePaint,
                drawFillPaint = drawFillPaint,
                clearStrokePaint = clearStrokePaint,
                clearFillPaint = clearFillPaint,
            )
        }
    }

    private fun drawSingleStroke(
        canvas: Canvas,
        stroke: ManualStroke,
        drawStrokePaint: Paint,
        drawFillPaint: Paint,
        clearStrokePaint: Paint,
        clearFillPaint: Paint,
    ) {
        if (stroke.points.isEmpty()) return
        val r = stroke.radiusBasePx.coerceAtLeast(0.8f)
        if (stroke.points.size == 1) {
            val p0 = stroke.points[0]
            canvas.drawCircle(p0.x, p0.y, r, if (stroke.isDrawInk) drawFillPaint else clearFillPaint)
        } else {
            val paint = if (stroke.isDrawInk) drawStrokePaint else clearStrokePaint
            paint.strokeWidth = r * 2f
            canvas.drawPath(stroke.cachedPath, paint)
        }
    }

    fun renderPreviewBitmap(
        baseWidth: Int,
        baseHeight: Int,
        transparentBaseInk: Bitmap?,
        layers: List<DrawingLayer>,
        maxOutputSide: Int = 1600,
    ): ExportedLineResult {
        val safeBaseW = baseWidth.coerceAtLeast(1)
        val safeBaseH = baseHeight.coerceAtLeast(1)
        val bounds = computeExportBounds(safeBaseW, safeBaseH, layers)
        val widthScaleRatio = (bounds.width / safeBaseW.toFloat()).coerceAtLeast(0.05f)
        val maxSide = max(bounds.width, bounds.height).coerceAtLeast(1f)
        val scale = min(1f, maxOutputSide.toFloat() / maxSide)
        val outW = max(16, (bounds.width * scale).roundToInt())
        val outH = max(16, (bounds.height * scale).roundToInt())

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)

        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val drawStrokePaint = createInkStrokePaint()
        val drawFillPaint = createInkFillPaint()
        val clearStrokePaint = createClearStrokePaint()
        val clearFillPaint = createClearFillPaint()
        val baseDst = RectF(0f, 0f, safeBaseW.toFloat(), safeBaseH.toFloat())

        for (layer in layers) {
            if (!layer.isVisible) continue
            val saveCount = if (layer.hasEraseStrokes) {
                canvas.saveLayer(0f, 0f, outW.toFloat(), outH.toFloat(), null)
            } else {
                canvas.save()
            }
            canvas.scale(outW.toFloat() / bounds.width, outH.toFloat() / bounds.height)
            canvas.translate(-bounds.left, -bounds.top)
            if (layer.isBase && transparentBaseInk != null) {
                canvas.drawBitmap(transparentBaseInk, null, baseDst, bitmapPaint)
            }
            drawStrokeListOnCanvas(
                canvas = canvas,
                strokes = layer.strokes,
                activeStroke = null,
                drawStrokePaint = drawStrokePaint,
                drawFillPaint = drawFillPaint,
                clearStrokePaint = clearStrokePaint,
                clearFillPaint = clearFillPaint,
            )
            canvas.restoreToCount(saveCount)
        }

        return ExportedLineResult(out, widthScaleRatio)
    }

    fun createInkStrokePaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = INK_COLOR
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun createInkFillPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = INK_COLOR
        style = Paint.Style.FILL
    }

    fun createClearStrokePaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun createClearFillPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        style = Paint.Style.FILL
    }

    const val INK_COLOR = 0xFF141414.toInt()
}
