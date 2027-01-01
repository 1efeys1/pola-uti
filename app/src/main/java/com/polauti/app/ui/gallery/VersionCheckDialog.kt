package com.polauti.app.ui.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.polauti.app.ui.theme.PolaUtiColors
import com.polauti.app.updater.GithubReleaseChecker

@Composable
fun VersionCheckDialog(
    currentVersion: String,
    dialogState: ManualVersionCheckUi,
    bannerState: UpdateBannerState?,
    onCheckAgain: () -> Unit,
    onStartDownload: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = PolaUtiColors.CardWhite,
            border = BorderStroke(2.dp, PolaUtiColors.BorderWarm),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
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
                            imageVector = Icons.Rounded.SystemUpdateAlt,
                            contentDescription = null,
                            tint = PolaUtiColors.BotanicalGreen,
                        )
                        Text(
                            text = "Info Versi & Pembaruan",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.InkPrimary,
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tutup", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = PolaUtiColors.SurfaceMuted,
                    border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = PolaUtiColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Versi terpasang di perangkat ini: v$currentVersion",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PolaUtiColors.InkPrimary,
                        )
                    }
                }

                when (dialogState) {
                    ManualVersionCheckUi.Hidden -> Unit

                    ManualVersionCheckUi.Checking -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = PolaUtiColors.SurfaceMuted,
                            border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = PolaUtiColors.BotanicalGreen,
                                    strokeWidth = 3.dp,
                                )
                                Text(
                                    text = "Sedang memeriksa versi terbaru di GitHub...",
                                    fontSize = 15.sp,
                                    color = PolaUtiColors.InkPrimary,
                                )
                            }
                        }
                    }

                    is ManualVersionCheckUi.UpToDate -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = PolaUtiColors.BotanicalGreenSoft,
                            border = BorderStroke(1.5.dp, PolaUtiColors.BotanicalGreenBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = PolaUtiColors.BotanicalGreen,
                                    modifier = Modifier.size(26.dp),
                                )
                                Text(
                                    text = "Aplikasi sudah versi paling baru (${dialogState.latestTag}).",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PolaUtiColors.BotanicalGreenDark,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onCheckAgain,
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, PolaUtiColors.BorderStrong),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Periksa Ulang", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    is ManualVersionCheckUi.UpdateFound -> {
                        val isDownloading = bannerState?.isDownloading == true
                        val progressPct = bannerState?.progressPercent ?: 0
                        val hint = bannerState?.statusHint

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = PolaUtiColors.BotanicalGreenSoft,
                            border = BorderStroke(1.5.dp, PolaUtiColors.BotanicalGreenBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Tersedia versi baru: ${dialogState.update.versionTag}",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PolaUtiColors.BotanicalGreenDark,
                                )
                                if (isDownloading) {
                                    Text(
                                        text = "Mengunduh pembaruan... $progressPct%",
                                        fontSize = 14.sp,
                                        color = PolaUtiColors.InkPrimary,
                                    )
                                    LinearProgressIndicator(
                                        progress = { (progressPct / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = PolaUtiColors.BotanicalGreen,
                                        trackColor = Color.White,
                                    )
                                } else {
                                    if (hint != null) {
                                        Text(
                                            text = hint,
                                            fontSize = 14.sp,
                                            color = PolaUtiColors.Terracotta,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Button(
                                            onClick = onStartDownload,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = PolaUtiColors.BotanicalGreen,
                                                contentColor = Color.White,
                                            ),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Perbarui Sekarang",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenInBrowser(dialogState.update.releasePageUrl) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.5.dp, PolaUtiColors.BotanicalGreenBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.White,
                                            contentColor = PolaUtiColors.BotanicalGreenDark,
                                        ),
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Unduh lewat Browser",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Tips: Jika muncul pesan \"aplikasi tidak terinstal / paket bertentangan\", hapus aplikasi Pola Uti versi percobaan lama 1 kali lalu pasang versi ini.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = PolaUtiColors.InkSecondary,
                        )
                    }

                    is ManualVersionCheckUi.Failed -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = PolaUtiColors.Terracotta.copy(alpha = 0.08f),
                            border = BorderStroke(1.5.dp, PolaUtiColors.Terracotta.copy(alpha = 0.35f)),
                        ) {
                            Text(
                                text = dialogState.reason,
                                modifier = Modifier.padding(16.dp),
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                color = PolaUtiColors.InkPrimary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onCheckAgain,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PolaUtiColors.BotanicalGreen,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Coba Lagi", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onOpenInBrowser(GithubReleaseChecker.LATEST_WEB_RELEASE_URL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, PolaUtiColors.BorderStrong),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Buka GitHub di Browser", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
