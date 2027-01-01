package com.polauti.app.ui.project

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.polauti.app.ui.theme.PolaUtiColors
import kotlin.math.ceil

@Composable
fun FixedCmRulers(
    pxPerCm: Float,
    topBarOffset: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4D5650.toInt()
            textSize = with(density) { 10.sp.toPx() }
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val rulerBg = Color(0xFFFAF8F4).copy(alpha = 0.94f)
    val majorTick = Color(0xFF6E7771)
    val minorTick = Color(0xFFA3ACA6)

    Box(modifier = modifier.fillMaxSize()) {
        // Top ruler bar positioned right below floating top bar
        Canvas(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = topBarOffset, start = 28.dp)
                .fillMaxWidth()
                .height(28.dp)
                .background(rulerBg),
        ) {
            val maxCm = ceil(size.width / pxPerCm).toInt() + 1
            for (cm in 0..maxCm) {
                val x = cm * pxPerCm
                drawLine(
                    color = majorTick,
                    start = Offset(x, size.height * 0.45f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.2.dp.toPx(),
                )
                val halfX = x + pxPerCm * 0.5f
                if (halfX < size.width) {
                    drawLine(
                        color = minorTick,
                        start = Offset(halfX, size.height * 0.68f),
                        end = Offset(halfX, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                if (cm > 0 && x < size.width - 14f) {
                    drawContext.canvas.nativeCanvas.drawText(
                        cm.toString(),
                        x + 4f,
                        size.height * 0.44f,
                        textPaint,
                    )
                }
            }
            drawLine(
                color = PolaUtiColors.BorderWarm,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // Left ruler bar starting right below corner badge
        Canvas(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = topBarOffset + 28.dp)
                .width(28.dp)
                .fillMaxHeight()
                .background(rulerBg),
        ) {
            val maxCm = ceil(size.height / pxPerCm).toInt() + 1
            for (cm in 0..maxCm) {
                val y = cm * pxPerCm
                drawLine(
                    color = majorTick,
                    start = Offset(size.width * 0.48f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.2.dp.toPx(),
                )
                val halfY = y + pxPerCm * 0.5f
                if (halfY < size.height) {
                    drawLine(
                        color = minorTick,
                        start = Offset(size.width * 0.70f, halfY),
                        end = Offset(size.width, halfY),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                if (cm > 0 && y < size.height - 12f) {
                    drawContext.canvas.nativeCanvas.drawText(
                        cm.toString(),
                        4f,
                        y + with(density) { 10.sp.toPx() },
                        textPaint,
                    )
                }
            }
            drawLine(
                color = PolaUtiColors.BorderWarm,
                start = Offset(size.width, 0f),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // Corner cm badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = topBarOffset)
                .width(28.dp)
                .height(28.dp)
                .background(PolaUtiColors.SurfaceBar),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "cm",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = PolaUtiColors.InkSecondary,
            )
        }
    }
}
