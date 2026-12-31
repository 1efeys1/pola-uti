package com.polauti.app.ui.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.polauti.app.data.RulerCalibrationStore
import com.polauti.app.ui.theme.PolaUtiColors

@Composable
fun RulerCalibrationDialog(
    initialPxPerCm: Float,
    defaultPxPerCm: Float,
    onDismiss: () -> Unit,
    onSave: (Float) -> Unit,
) {
    var tempPxPerCm by remember(initialPxPerCm) { mutableFloatStateOf(initialPxPerCm) }
    val density = LocalDensity.current
    val fiveCmWidthDp = with(density) { (5f * tempPxPerCm).toDp() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = PolaUtiColors.CardWhite,
            border = BorderStroke(2.dp, PolaUtiColors.BorderWarm),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Straighten,
                            contentDescription = null,
                            tint = PolaUtiColors.BotanicalGreen,
                        )
                        Text(
                            text = "Kalibrasi Penggaris Layar (1x Saja)",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.InkPrimary,
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Tutup", fontWeight = FontWeight.Bold)
                    }
                }

                Text(
                    text = "Tempelkan penggaris fisik di atas garis hijau ini, lalu tekan tombol Pendekkan atau Panjangkan sampai panjangnya persis 5 cm.",
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = PolaUtiColors.InkSecondary,
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = PolaUtiColors.SurfaceMuted,
                    border = BorderStroke(2.dp, PolaUtiColors.BorderWarm),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 26.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(36.dp)
                                    .background(PolaUtiColors.BotanicalGreen, RoundedCornerShape(2.dp)),
                            )
                            Box(
                                modifier = Modifier
                                    .width(fiveCmWidthDp)
                                    .height(10.dp)
                                    .background(PolaUtiColors.BotanicalGreen),
                            )
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(36.dp)
                                    .background(PolaUtiColors.BotanicalGreen, RoundedCornerShape(2.dp)),
                            )
                        }
                        Text(
                            text = "5,0 cm",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.BotanicalGreen,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                ) {
                    OutlinedButton(
                        onClick = {
                            tempPxPerCm = (tempPxPerCm - 1.5f)
                                .coerceIn(RulerCalibrationStore.MIN_PX_PER_CM, RulerCalibrationStore.MAX_PX_PER_CM)
                        },
                        modifier = Modifier.height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.dp, PolaUtiColors.BorderStrong),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pendekkan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            tempPxPerCm = (tempPxPerCm + 1.5f)
                                .coerceIn(RulerCalibrationStore.MIN_PX_PER_CM, RulerCalibrationStore.MAX_PX_PER_CM)
                        },
                        modifier = Modifier.height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.dp, PolaUtiColors.BorderStrong),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Panjangkan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { tempPxPerCm = defaultPxPerCm }) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Bawaan", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onSave(tempPxPerCm) },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PolaUtiColors.BotanicalGreen,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Sudah Pas 5 cm — Simpan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
