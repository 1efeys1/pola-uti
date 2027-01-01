package com.polauti.app.ui.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Undo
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.polauti.app.engine.ThicknessRenderer
import com.polauti.app.ui.theme.PolaUtiColors
import kotlin.math.roundToInt

@Composable
fun RefineSidebar(
    canvasTool: CanvasTool,
    thickness: Int,
    penSize: PenBrushSize,
    brushSize: EraserBrushSize,
    canUndo: Boolean,
    onSelectTool: (CanvasTool) -> Unit,
    onThicknessChange: (Int) -> Unit,
    onSelectPenSize: (PenBrushSize) -> Unit,
    onSelectBrush: (EraserBrushSize) -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .width(285.dp)
            .fillMaxHeight(),
        color = PolaUtiColors.SurfaceMuted.copy(alpha = 0.97f),
        shadowElevation = 12.dp,
        border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Edit & Rapikan Garis",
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
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tutup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Ketebalan Garis",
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

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PolaUtiColors.CardWhite,
                    border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (canvasTool == CanvasTool.DRAW) {
                            Text(
                                text = "Ukuran Pena",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PolaUtiColors.InkPrimary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PenBrushSize.entries.forEach { preset ->
                                    val selected = preset == penSize
                                    Surface(
                                        onClick = { onSelectPenSize(preset) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) PolaUtiColors.BotanicalGreenSoft else PolaUtiColors.SurfaceMuted,
                                        border = BorderStroke(
                                            width = if (selected) 2.dp else 1.5.dp,
                                            color = if (selected) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderWarm,
                                        ),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = preset.label,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Ukuran Penghapus",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PolaUtiColors.InkPrimary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                EraserBrushSize.entries.forEach { preset ->
                                    val selected = preset == brushSize
                                    Surface(
                                        onClick = { onSelectBrush(preset) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) PolaUtiColors.BotanicalGreenSoft else PolaUtiColors.SurfaceMuted,
                                        border = BorderStroke(
                                            width = if (selected) 2.dp else 1.5.dp,
                                            color = if (selected) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderWarm,
                                        ),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = preset.label,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkPrimary,
                                            )
                                        }
                                    }
                                }
                            }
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
                        Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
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
                Text("Selesai Rapikan", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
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
