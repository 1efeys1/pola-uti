package com.polauti.app.ui.importing

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.polauti.app.ui.theme.PolaUtiColors
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class CropDragHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, INSIDE, NONE
}

@Composable
fun CropWorkspace(
    bitmap: Bitmap,
    angleDeg: Float,
    cropRect: NormalizedCropRect,
    onCropRectChange: (NormalizedCropRect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val latestCrop by rememberUpdatedState(cropRect)
    val latestOnChange by rememberUpdatedState(onCropRectChange)

    var imageDrawRect by remember { mutableStateOf(Rect.Zero) }
    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }

    Box(
        modifier = modifier
            .background(PolaUtiColors.CropBackdrop)
            .pointerInput(bitmap) {
                val hitRadiusPx = 42.dp.toPx()
                detectDragGestures(
                    onDragStart = { start ->
                        val rect = imageDrawRect
                        if (rect.width <= 1f || rect.height <= 1f) {
                            activeHandle = CropDragHandle.NONE
                            return@detectDragGestures
                        }
                        val c = latestCrop
                        val l = rect.left + c.left * rect.width
                        val t = rect.top + c.top * rect.height
                        val r = rect.left + c.right * rect.width
                        val b = rect.top + c.bottom * rect.height

                        activeHandle = when {
                            hypot(start.x - l, start.y - t) <= hitRadiusPx -> CropDragHandle.TOP_LEFT
                            hypot(start.x - r, start.y - t) <= hitRadiusPx -> CropDragHandle.TOP_RIGHT
                            hypot(start.x - l, start.y - b) <= hitRadiusPx -> CropDragHandle.BOTTOM_LEFT
                            hypot(start.x - r, start.y - b) <= hitRadiusPx -> CropDragHandle.BOTTOM_RIGHT
                            start.x in l..r && start.y in t..b -> CropDragHandle.INSIDE
                            else -> CropDragHandle.NONE
                        }
                    },
                    onDragEnd = { activeHandle = CropDragHandle.NONE },
                    onDragCancel = { activeHandle = CropDragHandle.NONE },
                    onDrag = { change, dragAmount ->
                        val rect = imageDrawRect
                        if (activeHandle == CropDragHandle.NONE || rect.width <= 1f || rect.height <= 1f) {
                            return@detectDragGestures
                        }
                        change.consume()
                        val dx = dragAmount.x / rect.width
                        val dy = dragAmount.y / rect.height
                        val c = latestCrop
                        val minSize = 0.16f

                        val updated = when (activeHandle) {
                            CropDragHandle.TOP_LEFT -> c.copy(
                                left = (c.left + dx).coerceIn(0f, c.right - minSize),
                                top = (c.top + dy).coerceIn(0f, c.bottom - minSize),
                            )
                            CropDragHandle.TOP_RIGHT -> c.copy(
                                right = (c.right + dx).coerceIn(c.left + minSize, 1f),
                                top = (c.top + dy).coerceIn(0f, c.bottom - minSize),
                            )
                            CropDragHandle.BOTTOM_LEFT -> c.copy(
                                left = (c.left + dx).coerceIn(0f, c.right - minSize),
                                bottom = (c.bottom + dy).coerceIn(c.top + minSize, 1f),
                            )
                            CropDragHandle.BOTTOM_RIGHT -> c.copy(
                                right = (c.right + dx).coerceIn(c.left + minSize, 1f),
                                bottom = (c.bottom + dy).coerceIn(c.top + minSize, 1f),
                            )
                            CropDragHandle.INSIDE -> {
                                val w = c.right - c.left
                                val h = c.bottom - c.top
                                val nl = (c.left + dx).coerceIn(0f, 1f - w)
                                val nt = (c.top + dy).coerceIn(0f, 1f - h)
                                NormalizedCropRect(nl, nt, nl + w, nt + h)
                            }
                            CropDragHandle.NONE -> c
                        }
                        latestOnChange(updated)
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 28.dp.toPx()
            val availW = (size.width - pad * 2f).coerceAtLeast(10f)
            val availH = (size.height - pad * 2f).coerceAtLeast(10f)
            val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val imgLeft = (size.width - drawW) / 2f
            val imgTop = (size.height - drawH) / 2f
            imageDrawRect = Rect(imgLeft, imgTop, imgLeft + drawW, imgTop + drawH)

            drawRect(
                color = Color.White,
                topLeft = Offset(imgLeft, imgTop),
                size = Size(drawW, drawH),
            )
            rotate(degrees = angleDeg, pivot = Offset(imgLeft + drawW / 2f, imgTop + drawH / 2f)) {
                drawImage(
                    image = imageBitmap,
                    dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt()),
                    dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                )
            }

            val cl = imgLeft + cropRect.left * drawW
            val ct = imgTop + cropRect.top * drawH
            val cr = imgLeft + cropRect.right * drawW
            val cb = imgTop + cropRect.bottom * drawH
            val cw = cr - cl
            val ch = cb - ct

            // Dim outside crop rectangle
            val scrimPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                addRect(Rect(cl, ct, cr, cb))
            }
            drawPath(scrimPath, color = Color.Black.copy(alpha = 0.50f))

            // 3x3 guide grid
            val guideColor = Color.White.copy(alpha = 0.45f)
            val guideStroke = 1.dp.toPx()
            drawLine(guideColor, Offset(cl, ct + ch / 3f), Offset(cr, ct + ch / 3f), guideStroke)
            drawLine(guideColor, Offset(cl, ct + ch * 2f / 3f), Offset(cr, ct + ch * 2f / 3f), guideStroke)
            drawLine(guideColor, Offset(cl + cw / 3f, ct), Offset(cl + cw / 3f, cb), guideStroke)
            drawLine(guideColor, Offset(cl + cw * 2f / 3f, ct), Offset(cl + cw * 2f / 3f, cb), guideStroke)

            // Crisp crop border
            drawRect(
                color = Color.White,
                topLeft = Offset(cl, ct),
                size = Size(cw, ch),
                style = Stroke(width = 3.dp.toPx()),
            )

            // Four large round corner handles
            val handleRadius = 13.dp.toPx()
            val corners = listOf(
                Offset(cl, ct),
                Offset(cr, ct),
                Offset(cl, cb),
                Offset(cr, cb),
            )
            corners.forEach { corner ->
                drawCircle(color = PolaUtiColors.BotanicalGreen, radius = handleRadius, center = corner)
                drawCircle(
                    color = Color.White,
                    radius = handleRadius,
                    center = corner,
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
    }
}
