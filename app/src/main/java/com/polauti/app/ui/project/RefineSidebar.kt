package com.polauti.app.ui.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.polauti.app.engine.ThicknessRenderer
import com.polauti.app.ui.theme.PolaUtiColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun RefineSidebar(
    canvasTool: CanvasTool,
    thickness: Int,
    penDiameterDp: Float,
    eraserDiameterDp: Float,
    layers: List<DrawingLayer>,
    activeLayerId: String,
    canUndo: Boolean,
    onSelectTool: (CanvasTool) -> Unit,
    onThicknessChange: (Int) -> Unit,
    onPenDiameterChange: (Float) -> Unit,
    onEraserDiameterChange: (Float) -> Unit,
    onAddLayer: () -> Unit,
    onSelectLayer: (String) -> Unit,
    onToggleLayerVisibility: (String) -> Unit,
    onMoveLayerUp: (String) -> Unit,
    onMoveLayerDown: (String) -> Unit,
    onRenameLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLayerName = layers.firstOrNull { it.id == activeLayerId }?.name ?: "Layer"

    Surface(
        modifier = modifier
            .width(286.dp)
            .fillMaxHeight(),
        color = PolaUtiColors.SurfaceMuted.copy(alpha = 0.97f),
        shadowElevation = 12.dp,
        border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Edit & Layer Garis",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = PolaUtiColors.InkPrimary,
                    )
                    OutlinedButton(
                        onClick = onClose,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PolaUtiColors.BorderStrong),
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Kecilkan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(PolaUtiColors.BorderWarm),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Mode Sentuhan Layar",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PolaUtiColors.InkSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ToolChoiceButton(
                            label = "Gambar",
                            icon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            selected = canvasTool == CanvasTool.DRAW,
                            onClick = { onSelectTool(CanvasTool.DRAW) },
                            modifier = Modifier.weight(1f),
                        )
                        ToolChoiceButton(
                            label = "Hapus",
                            icon = { Icon(Icons.Rounded.AutoFixOff, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            selected = canvasTool == CanvasTool.ERASE,
                            onClick = { onSelectTool(CanvasTool.ERASE) },
                            modifier = Modifier.weight(1f),
                        )
                        ToolChoiceButton(
                            label = "Geser",
                            icon = { Icon(Icons.Rounded.PanTool, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            selected = canvasTool == CanvasTool.MOVE,
                            onClick = { onSelectTool(CanvasTool.MOVE) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PolaUtiColors.CardWhite,
                    border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when (canvasTool) {
                            CanvasTool.DRAW -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Ketebalan Pena",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PolaUtiColors.InkPrimary,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(PolaUtiColors.SurfaceMuted, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(penDiameterDp.coerceIn(2.5f, 24f).dp)
                                                    .background(Color(PatternLayerRasterizer.INK_COLOR), CircleShape),
                                            )
                                        }
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", penDiameterDp)} pt",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PolaUtiColors.BotanicalGreen,
                                        )
                                    }
                                }
                                Slider(
                                    value = penDiameterDp,
                                    onValueChange = onPenDiameterChange,
                                    valueRange = ProjectUiState.MIN_PEN_DP..ProjectUiState.MAX_PEN_DP,
                                    colors = SliderDefaults.colors(
                                        thumbColor = PolaUtiColors.BotanicalGreen,
                                        activeTrackColor = PolaUtiColors.BotanicalGreen,
                                    ),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    PenBrushPreset.entries.forEach { preset ->
                                        val selected = abs(penDiameterDp - preset.diameterDp) < 0.7f
                                        SizePresetChip(
                                            label = preset.label,
                                            selected = selected,
                                            onClick = { onPenDiameterChange(preset.diameterDp) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                Text(
                                    text = "Menggambar bebas di seluruh layar pada: $activeLayerName",
                                    fontSize = 12.sp,
                                    color = PolaUtiColors.InkSecondary,
                                )
                            }

                            CanvasTool.ERASE -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Ukuran Penghapus",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PolaUtiColors.InkPrimary,
                                    )
                                    Text(
                                        text = "${eraserDiameterDp.roundToInt()} pt",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PolaUtiColors.BotanicalGreen,
                                    )
                                }
                                Slider(
                                    value = eraserDiameterDp,
                                    onValueChange = onEraserDiameterChange,
                                    valueRange = ProjectUiState.MIN_ERASER_DP..ProjectUiState.MAX_ERASER_DP,
                                    colors = SliderDefaults.colors(
                                        thumbColor = PolaUtiColors.BotanicalGreen,
                                        activeTrackColor = PolaUtiColors.BotanicalGreen,
                                    ),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    EraserBrushPreset.entries.forEach { preset ->
                                        val selected = abs(eraserDiameterDp - preset.diameterDp) < 3f
                                        SizePresetChip(
                                            label = preset.label,
                                            selected = selected,
                                            onClick = { onEraserDiameterChange(preset.diameterDp) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                Text(
                                    text = "Menghapus hanya di: $activeLayerName",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PolaUtiColors.BotanicalGreenDark,
                                )
                            }

                            CanvasTool.MOVE -> {
                                Text(
                                    text = "Seret dengan 1 jari untuk menggeser semua layer bersama, atau cubit 2 jari untuk mengubah ukuran cm.",
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = PolaUtiColors.InkSecondary,
                                )
                            }
                        }
                    }
                }

                // Photoshop-style Layer Panel (topmost layer rendered first in the list)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PolaUtiColors.CardWhite,
                    border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = PolaUtiColors.BotanicalGreen,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Layer (${layers.size})",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PolaUtiColors.InkPrimary,
                                )
                            }
                            Button(
                                onClick = onAddLayer,
                                modifier = Modifier.height(38.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PolaUtiColors.BotanicalGreen,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Layer", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        val displayLayers = layers.asReversed()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            displayLayers.forEach { layer ->
                                val actualIndex = layers.indexOfFirst { it.id == layer.id }
                                val isSelected = layer.id == activeLayerId
                                val canMoveUp = !layer.isBase && actualIndex < layers.lastIndex
                                val canMoveDown = !layer.isBase && actualIndex > 1

                                LayerRowCard(
                                    layer = layer,
                                    selected = isSelected,
                                    canMoveUp = canMoveUp,
                                    canMoveDown = canMoveDown,
                                    onSelect = { onSelectLayer(layer.id) },
                                    onToggleVisibility = { onToggleLayerVisibility(layer.id) },
                                    onMoveUp = { onMoveLayerUp(layer.id) },
                                    onMoveDown = { onMoveLayerDown(layer.id) },
                                    onRename = { onRenameLayer(layer.id) },
                                    onDelete = { onDeleteLayer(layer.id) },
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PolaUtiColors.CardWhite,
                    border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Ketebalan Pola Dasar",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PolaUtiColors.InkPrimary,
                            )
                            Text(
                                text = ThicknessRenderer.labelFor(thickness),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PolaUtiColors.BotanicalGreen,
                            )
                        }
                        Slider(
                            value = thickness.toFloat(),
                            onValueChange = { onThicknessChange(it.roundToInt()) },
                            valueRange = 1f..5f,
                            steps = 3,
                            colors = SliderDefaults.colors(
                                thumbColor = PolaUtiColors.BotanicalGreen,
                                activeTrackColor = PolaUtiColors.BotanicalGreen,
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Tipis", fontSize = 12.sp, color = PolaUtiColors.InkSecondary, fontWeight = FontWeight.Medium)
                            Text("Tebal", fontSize = 12.sp, color = PolaUtiColors.InkSecondary, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onUndo,
                        enabled = canUndo,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, PolaUtiColors.BorderStrong),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Undo", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, PolaUtiColors.BorderStrong),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onFinish,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PolaUtiColors.BotanicalGreen,
                    contentColor = Color.White,
                ),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tutup Panel", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LayerRowCard(
    layer: DrawingLayer,
    selected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) PolaUtiColors.BotanicalGreenSoft else PolaUtiColors.SurfaceMuted,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderWarm,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = layer.name,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (layer.isVisible) PolaUtiColors.InkPrimary else PolaUtiColors.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (layer.isBase) {
                            if (layer.strokes.isEmpty()) "Pola Dasar" else "Pola Dasar · ${layer.strokes.size} edit"
                        } else {
                            if (layer.strokes.isEmpty()) "Kosong" else "${layer.strokes.size} coretan"
                        },
                        fontSize = 11.sp,
                        color = PolaUtiColors.InkSecondary,
                    )
                }
                Spacer(Modifier.width(6.dp))
                OutlinedButton(
                    onClick = onToggleVisibility,
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(
                        1.dp,
                        if (layer.isVisible) PolaUtiColors.BotanicalGreenBorder else PolaUtiColors.BorderStrong,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = if (layer.isVisible) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkSecondary,
                    ),
                ) {
                    Icon(
                        imageVector = if (layer.isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (layer.isVisible) "Tampil" else "Sembunyi",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (selected && !layer.isBase) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LayerActionButton(
                        label = "Naik",
                        icon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        enabled = canMoveUp,
                        isDanger = false,
                        onClick = onMoveUp,
                        modifier = Modifier.weight(1f),
                    )
                    LayerActionButton(
                        label = "Turun",
                        icon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        enabled = canMoveDown,
                        isDanger = false,
                        onClick = onMoveDown,
                        modifier = Modifier.weight(1f),
                    )
                    LayerActionButton(
                        label = "Nama",
                        icon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        enabled = true,
                        isDanger = false,
                        onClick = onRename,
                        modifier = Modifier.weight(1f),
                    )
                    LayerActionButton(
                        label = "Hapus",
                        icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        enabled = true,
                        isDanger = true,
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LayerActionButton(
    label: String,
    icon: @Composable () -> Unit,
    enabled: Boolean,
    isDanger: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(34.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (isDanger && enabled) PolaUtiColors.DangerBorder else PolaUtiColors.BorderStrong,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isDanger && enabled) PolaUtiColors.DangerBg else Color.White,
            contentColor = if (isDanger) PolaUtiColors.DangerInk else PolaUtiColors.InkPrimary,
        ),
    ) {
        icon()
        Spacer(Modifier.width(2.dp))
        Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun SizePresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) PolaUtiColors.BotanicalGreenSoft else PolaUtiColors.SurfaceMuted,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.5.dp,
            color = if (selected) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderWarm,
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkPrimary,
            )
        }
    }
}

@Composable
private fun ToolChoiceButton(
    label: String,
    icon: @Composable () -> Unit,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PolaUtiColors.BotanicalGreenSoft else PolaUtiColors.CardWhite,
        border = BorderStroke(
            width = 2.dp,
            color = if (selected) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderWarm,
        ),
        contentColor = if (selected) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkPrimary,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            icon()
            Spacer(Modifier.height(3.dp))
            Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
