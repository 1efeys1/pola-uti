package com.polauti.app.ui.gallery

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.polauti.app.data.ProjectEntity
import com.polauti.app.ui.components.formatCm
import com.polauti.app.ui.theme.PolaUtiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onAddNew: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenPrintDraft: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingDelete by remember { mutableStateOf<ProjectEntity?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onHostResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PolaUtiColors.WarmLinen),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = PolaUtiColors.CardWhite,
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HoopLogoBadge()
                    Column {
                        Text(
                            text = "Pola Uti",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.InkPrimary,
                        )
                        Text(
                            text = "Koleksi pola & panduan jiplak · v${state.currentVersion}",
                            fontSize = 13.sp,
                            color = PolaUtiColors.InkSecondary,
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.allCount > 0 || state.draftCount > 0) {
                        OutlinedButton(
                            onClick = onOpenPrintDraft,
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (state.draftCount > 0) 2.dp else 1.5.dp,
                                color = if (state.draftCount > 0) PolaUtiColors.PrintSlate else PolaUtiColors.BorderStrong,
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (state.draftCount > 0) PolaUtiColors.PrintSlate.copy(alpha = 0.10f) else PolaUtiColors.SurfaceMuted,
                                contentColor = if (state.draftCount > 0) PolaUtiColors.PrintSlate else PolaUtiColors.InkPrimary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.draftCount > 0) "Draft A4 (${state.draftCount})" else "Cetak A4",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = viewModel::openCalibration,
                        modifier = Modifier.height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(2.dp, PolaUtiColors.BorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PolaUtiColors.SurfaceMuted,
                            contentColor = PolaUtiColors.InkPrimary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Straighten,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Kalibrasi Penggaris",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Button(
                        onClick = onAddNew,
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PolaUtiColors.BotanicalGreen,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Tambah Pola Baru",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(PolaUtiColors.BorderWarm),
        )

        val banner = state.updateBanner
        if (banner != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                shape = RoundedCornerShape(14.dp),
                color = PolaUtiColors.BotanicalGreenSoft,
                border = BorderStroke(1.5.dp, PolaUtiColors.BotanicalGreenBorder),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ada versi baru Pola Uti (${banner.update.versionTag})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = PolaUtiColors.BotanicalGreenDark,
                            )
                            val hint = banner.statusHint
                            if (banner.isDownloading) {
                                Text(
                                    text = "Mengunduh pembaruan... ${banner.progressPercent}%",
                                    fontSize = 13.sp,
                                    color = PolaUtiColors.InkSecondary,
                                )
                            } else if (hint != null) {
                                Text(
                                    text = hint,
                                    fontSize = 13.sp,
                                    color = PolaUtiColors.InkSecondary,
                                )
                            }
                        }
                        if (!banner.isDownloading) {
                            Spacer(Modifier.width(12.dp))
                            Button(
                                onClick = viewModel::startUpdateDownload,
                                modifier = Modifier.height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PolaUtiColors.BotanicalGreen,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Perbarui", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (banner.isDownloading) {
                        LinearProgressIndicator(
                            progress = { (banner.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = PolaUtiColors.BotanicalGreen,
                            trackColor = Color.White,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterPill(
                    text = "Semua (${state.allCount})",
                    selected = state.filter == GalleryFilter.ALL,
                    onClick = { viewModel.setFilter(GalleryFilter.ALL) },
                )
                FilterPill(
                    text = "★ Favorit (${state.favCount})",
                    selected = state.filter == GalleryFilter.FAVORITE,
                    onClick = { viewModel.setFilter(GalleryFilter.FAVORITE) },
                )
                FilterPill(
                    text = "✓ Selesai (${state.doneCount})",
                    selected = state.filter == GalleryFilter.DONE,
                    onClick = { viewModel.setFilter(GalleryFilter.DONE) },
                )
            }
            OutlinedButton(
                onClick = viewModel::openAndCheckVersion,
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.5.dp, PolaUtiColors.BorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = PolaUtiColors.CardWhite,
                    contentColor = PolaUtiColors.InkPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdateAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Cek Versi (v${state.currentVersion})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (state.projects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PolaUtiColors.CardWhite,
                    border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = if (state.allCount == 0) {
                                "Belum ada pola tersimpan"
                            } else {
                                "Tidak ada pola pada filter ini"
                            },
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.InkPrimary,
                        )
                        Text(
                            text = if (state.allCount == 0) {
                                "Tekan tombol di bawah untuk memilih foto sulaman dari galeri atau kamera tablet."
                            } else {
                                "Pilih tab Semua untuk melihat koleksi pola lainnya."
                            },
                            fontSize = 15.sp,
                            color = PolaUtiColors.InkSecondary,
                        )
                        if (state.allCount == 0) {
                            Button(
                                onClick = onAddNew,
                                modifier = Modifier.height(52.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PolaUtiColors.BotanicalGreen,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Tambah Pola Baru", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 225.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(state.projects, key = { it.id }) { project ->
                    ProjectCard(
                        project = project,
                        previewPath = viewModel.previewFilePath(project.id),
                        onOpen = { onOpenProject(project.id) },
                        onRequestDelete = { pendingDelete = project },
                    )
                }
            }
        }
    }

    if (state.showCalibrationDialog) {
        RulerCalibrationDialog(
            initialPxPerCm = state.pxPerCm,
            defaultPxPerCm = viewModel.defaultPxPerCm,
            onDismiss = viewModel::closeCalibration,
            onSave = viewModel::saveCalibration,
        )
    }

    if (state.versionCheckDialog != ManualVersionCheckUi.Hidden) {
        VersionCheckDialog(
            currentVersion = state.currentVersion,
            dialogState = state.versionCheckDialog,
            bannerState = state.updateBanner,
            onCheckAgain = viewModel::openAndCheckVersion,
            onStartDownload = viewModel::startUpdateDownload,
            onOpenInBrowser = viewModel::openReleaseBrowserFallback,
            onDismiss = viewModel::dismissVersionCheckDialog,
        )
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus pola ini?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Pola \"${toDelete.title}\" akan dihapus permanen dari tablet ini.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProject(toDelete.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PolaUtiColors.DangerInk,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Ya, Hapus", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Batal", fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun HoopLogoBadge() {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PolaUtiColors.BotanicalGreen),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            val s = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(
                color = Color.White,
                radius = size.minDimension * 0.42f,
                center = Offset(size.width / 2f, size.height / 2f),
                style = s,
            )
            val vPath = Path().apply {
                moveTo(size.width * 0.5f, size.height * 0.16f)
                cubicTo(
                    size.width * 0.64f,
                    size.height * 0.34f,
                    size.width * 0.64f,
                    size.height * 0.66f,
                    size.width * 0.5f,
                    size.height * 0.84f,
                )
            }
            val hPath = Path().apply {
                moveTo(size.width * 0.16f, size.height * 0.5f)
                cubicTo(
                    size.width * 0.34f,
                    size.height * 0.36f,
                    size.width * 0.66f,
                    size.height * 0.36f,
                    size.width * 0.84f,
                    size.height * 0.5f,
                )
            }
            drawPath(vPath, Color.White, style = s)
            drawPath(hPath, Color.White, style = s)
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(48.dp),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) PolaUtiColors.BotanicalGreen else PolaUtiColors.CardWhite,
        border = if (selected) null else BorderStroke(2.dp, PolaUtiColors.BorderWarm),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) Color.White else PolaUtiColors.InkPrimary,
            )
        }
    }
}

@Composable
private fun ProjectCard(
    project: ProjectEntity,
    previewPath: String,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, previewPath, project.updatedAt) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(previewPath, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        color = PolaUtiColors.CardWhite,
        border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
        shadowElevation = 2.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = project.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Text(
                        text = "Memuat pola...",
                        fontSize = 13.sp,
                        color = PolaUtiColors.InkSecondary,
                    )
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                ) {
                    Text(
                        text = formatCm(project.widthCm),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PolaUtiColors.BotanicalGreen,
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (project.isFavorite) {
                        StatusCircleBadge(
                            bg = PolaUtiColors.FavoriteBg,
                            border = PolaUtiColors.FavoriteBorder,
                            tint = PolaUtiColors.FavoriteInk,
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = "Favorit", modifier = Modifier.size(16.dp))
                        }
                    }
                    if (project.isDone) {
                        StatusCircleBadge(
                            bg = PolaUtiColors.DoneBg,
                            border = PolaUtiColors.DoneBorder,
                            tint = PolaUtiColors.DoneInk,
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selesai", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PolaUtiColors.BorderWarm),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = project.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PolaUtiColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onRequestDelete,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = PolaUtiColors.DangerInk,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Hapus",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PolaUtiColors.DangerInk,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Buka",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.BotanicalGreen,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = PolaUtiColors.BotanicalGreen,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCircleBadge(
    bg: Color,
    border: Color,
    tint: Color,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.size(30.dp),
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, border),
        contentColor = tint,
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
