package com.polauti.app.ui.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.polauti.app.ui.theme.PolaUtiColors

@Composable
fun RefineQuickDock(
    canvasTool: CanvasTool,
    canUndo: Boolean,
    onSelectTool: (CanvasTool) -> Unit,
    onUndo: () -> Unit,
    onOpenPanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.width(68.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.95f),
        border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            QuickDockButton(
                label = "Gambar",
                selected = canvasTool == CanvasTool.DRAW,
                onClick = { onSelectTool(CanvasTool.DRAW) },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
            QuickDockButton(
                label = "Hapus",
                selected = canvasTool == CanvasTool.ERASE,
                onClick = { onSelectTool(CanvasTool.ERASE) },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
            QuickDockButton(
                label = "Geser",
                selected = canvasTool == CanvasTool.MOVE,
                onClick = { onSelectTool(CanvasTool.MOVE) },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.PanTool,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PolaUtiColors.BorderWarm),
            )

            QuickDockButton(
                label = "Undo",
                selected = false,
                enabled = canUndo,
                onClick = onUndo,
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
            QuickDockButton(
                label = "Panel",
                selected = false,
                accent = true,
                onClick = onOpenPanel,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun QuickDockButton(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    accent: Boolean = false,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val bg = when {
        selected -> PolaUtiColors.BotanicalGreenSoft
        accent -> PolaUtiColors.SurfaceMuted
        else -> Color.Transparent
    }
    val border = when {
        selected -> BorderStroke(2.dp, PolaUtiColors.BotanicalGreen)
        accent -> BorderStroke(1.dp, PolaUtiColors.BotanicalGreenBorder)
        else -> null
    }
    val contentColor = when {
        selected || accent -> PolaUtiColors.BotanicalGreenDark
        else -> PolaUtiColors.InkPrimary
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .alpha(if (enabled) 1f else 0.4f),
        shape = RoundedCornerShape(11.dp),
        color = bg,
        border = border,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            icon()
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}
