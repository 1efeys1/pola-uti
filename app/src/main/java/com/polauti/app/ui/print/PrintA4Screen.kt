package com.polauti.app.ui.print

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.polauti.app.data.ProjectEntity
import com.polauti.app.print.A4Spec
import com.polauti.app.print.PrintContentMode
import com.polauti.app.print.PrintSheetItem
import com.polauti.app.ui.components.formatCm
import com.polauti.app.ui.theme.PolaUtiColors
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PrintA4Screen(
    viewModel: PrintA4ViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage != null) {
            delay(2_800L)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(PolaUtiColors.WarmLinen)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = PolaUtiColors.CardWhite,
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.dp, PolaUtiColors.BorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PolaUtiColors.SurfaceMuted,
                            contentColor = PolaUtiColors.InkPrimary,
                        ),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kembali", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Draft Cetak Kertas A4",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.InkPrimary,
                        )
                        Text(
                            text = "Tersimpan otomatis — bisa ditambah motif lain kapan saja",
                            fontSize = 12.sp,
                            color = PolaUtiColors.InkSecondary,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            enabled = state.sheetItems.isNotEmpty(),
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, PolaUtiColors.DangerBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PolaUtiColors.DangerBg,
                                contentColor = PolaUtiColors.DangerInk,
                            ),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kosongkan", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = viewModel::autoPack,
                            enabled = state.sheetItems.isNotEmpty(),
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(2.dp, PolaUtiColors.BotanicalGreen),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PolaUtiColors.BotanicalGreenSoft,
                                contentColor = PolaUtiColors.BotanicalGreenDark,
                            ),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Susun Rapi", fontSize = 14.sp, fontWeight = FontWeight.Bold)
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

            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PolaUtiColors.BotanicalGreen)
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(16.dp),
                ) {
                    val isLandscape = maxWidth >= 700.dp

                    val sheetPane: @Composable (Modifier) -> Unit = { paneMod ->
                        Box(
                            modifier = paneMod,
                            contentAlignment = Alignment.Center,
                        ) {
                            A4InteractiveSheet(
                                items = state.sheetItems,
                                selectedUid = state.selectedUid,
                                lineBitmaps = state.lineBitmaps,
                                originalBitmaps = state.originalBitmaps,
                                onSelect = viewModel::selectItem,
                                onMove = viewModel::moveItem,
                            )
                        }
                    }

                    val controlPane: @Composable (Modifier) -> Unit = { panelMod ->
                        PrintControlsPanel(
                            availableProjects = state.availableProjects,
                            thumbnailBitmaps = state.lineBitmaps,
                            selectedItem = state.selectedItem,
                            totalCount = state.sheetItems.size,
                            isExporting = state.isExporting,
                            onSelectItemContentMode = viewModel::setSelectedContentMode,
                            onAddMotif = viewModel::addMotif,
                            onRemoveSelected = viewModel::removeSelected,
                            onDecreaseCm = { viewModel.stepSelectedWidthCm(-0.5f) },
                            onIncreaseCm = { viewModel.stepSelectedWidthCm(0.5f) },
                            onToggleMirror = viewModel::toggleSelectedMirror,
                            onRotate90 = viewModel::rotateSelected90,
                            onPrintDirect = { if (activity != null) viewModel.printDirect(activity) },
                            onSavePdf = viewModel::savePdf,
                            modifier = panelMod,
                        )
                    }

                    if (isLandscape) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            sheetPane(Modifier.weight(1f).fillMaxHeight())
                            controlPane(Modifier.width(380.dp).fillMaxHeight())
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            sheetPane(Modifier.weight(1f).fillMaxWidth())
                            controlPane(Modifier.fillMaxWidth().heightIn(max = 360.dp))
                        }
                    }
                }
            }
        }

        val message = state.statusMessage
        if (message != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp, start = 24.dp, end = 24.dp),
                shape = RoundedCornerShape(12.dp),
                color = PolaUtiColors.InkPrimary.copy(alpha = 0.94f),
                shadowElevation = 8.dp,
            ) {
                Text(
                    text = message,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text("Kosongkan draft kertas A4?", fontWeight = FontWeight.Bold) },
                text = { Text("Semua motif yang sedang disusun di kertas A4 akan dihapus dari draft.") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.clearSheet()
                            showClearConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PolaUtiColors.DangerInk,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text("Ya, Kosongkan", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text("Batal", fontWeight = FontWeight.Bold)
                    }
                },
            )
        }
    }
}

@Composable
private fun A4InteractiveSheet(
    items: List<PrintSheetItem>,
    selectedUid: Long?,
    lineBitmaps: Map<Long, Bitmap>,
    originalBitmaps: Map<Long, Bitmap>,
    onSelect: (Long) -> Unit,
    onMove: (Long, Float, Float) -> Unit,
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val ratio = A4Spec.WIDTH_CM / A4Spec.HEIGHT_CM
        val availW = with(density) { maxWidth.toPx() }
        val availH = with(density) { maxHeight.toPx() }
        val sheetW = min(availW, availH * ratio).coerceAtLeast(120f)
        val sheetH = sheetW / ratio
        val pxPerCm = sheetW / A4Spec.WIDTH_CM

        Surface(
            modifier = Modifier
                .width(with(density) { sheetW.toDp() })
                .height(with(density) { sheetH.toDp() }),
            color = Color.White,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, PolaUtiColors.BorderStrong),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Safe print margin dashed outline + A4 label
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val mPx = A4Spec.SAFE_MARGIN_CM * pxPerCm
                    val bottomPx = A4Spec.BOTTOM_RESERVED_CM * pxPerCm
                    drawRect(
                        color = Color(0xFFD7D0C4),
                        topLeft = Offset(mPx, mPx),
                        size = androidx.compose.ui.geometry.Size(
                            width = size.width - mPx * 2f,
                            height = size.height - mPx - bottomPx,
                        ),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                        ),
                    )
                }

                Text(
                    text = "A4 · 21 × 29,7 cm",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 8.dp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = PolaUtiColors.InkSecondary,
                )

                if (items.isEmpty()) {
                    Text(
                        text = "Draft kertas A4 masih kosong.\nKetuk motif di sebelah kanan untuk menambahkan.",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PolaUtiColors.InkSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }

                // Draggable motifs layer
                items.forEach { item ->
                    val bmp = if (item.contentMode == PrintContentMode.ORIGINAL) {
                        originalBitmaps[item.projectId] ?: lineBitmaps[item.projectId]
                    } else {
                        lineBitmaps[item.projectId] ?: originalBitmaps[item.projectId]
                    }
                    val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                    val isSelected = item.uid == selectedUid
                    val placedWpx = item.placedWidthCm * pxPerCm
                    val placedHpx = item.placedHeightCm * pxPerCm
                    val drawWpx = item.widthCm * pxPerCm
                    val drawHpx = item.unrotatedHeightCm * pxPerCm

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (item.xCm * pxPerCm).roundToInt(),
                                    (item.yCm * pxPerCm).roundToInt(),
                                )
                            }
                            .size(
                                width = with(density) { placedWpx.toDp() },
                                height = with(density) { placedHpx.toDp() },
                            )
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) PolaUtiColors.BotanicalGreen else Color(0xFFD6CEC0),
                                shape = RoundedCornerShape(4.dp),
                            )
                            .background(
                                if (isSelected) PolaUtiColors.BotanicalGreen.copy(alpha = 0.05f) else Color.Transparent,
                                RoundedCornerShape(4.dp),
                            )
                            .clickable { onSelect(item.uid) }
                            .pointerInput(item.uid, pxPerCm) {
                                detectDragGestures(
                                    onDragStart = { onSelect(item.uid) },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onMove(item.uid, dragAmount.x / pxPerCm, dragAmount.y / pxPerCm)
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (imgBmp != null) {
                            Image(
                                bitmap = imgBmp,
                                contentDescription = item.title,
                                modifier = Modifier
                                    .size(
                                        width = with(density) { drawWpx.toDp() },
                                        height = with(density) { drawHpx.toDp() },
                                    )
                                    .graphicsLayer {
                                        scaleX = if (item.isMirrored) -1f else 1f
                                        rotationZ = item.rotationDeg.toFloat()
                                    },
                                contentScale = ContentScale.FillBounds,
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp),
                            shape = RoundedCornerShape(4.dp),
                            color = Color.White.copy(alpha = 0.92f),
                            border = BorderStroke(0.8.dp, PolaUtiColors.BorderWarm),
                        ) {
                            Text(
                                text = if (item.contentMode == PrintContentMode.ORIGINAL) {
                                    "${formatCm(item.widthCm)} · Foto"
                                } else {
                                    formatCm(item.widthCm)
                                },
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = PolaUtiColors.BotanicalGreen,
                            )
                        }
                    }
                }

                // Bottom-left 5 cm verification rule preview
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            start = with(density) { (A4Spec.SAFE_MARGIN_CM * pxPerCm).toDp() },
                            bottom = 6.dp,
                        ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(2.dp).height(8.dp).background(Color.Black))
                        Box(
                            Modifier
                                .width(with(density) { (5f * pxPerCm).toDp() })
                                .height(2.dp)
                                .background(Color.Black),
                        )
                        Box(Modifier.width(2.dp).height(8.dp).background(Color.Black))
                    }
                    Text(
                        text = "Garis cek 5 cm",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrintControlsPanel(
    availableProjects: List<ProjectEntity>,
    thumbnailBitmaps: Map<Long, Bitmap>,
    selectedItem: PrintSheetItem?,
    totalCount: Int,
    isExporting: Boolean,
    onSelectItemContentMode: (PrintContentMode) -> Unit,
    onAddMotif: (ProjectEntity) -> Unit,
    onRemoveSelected: () -> Unit,
    onDecreaseCm: () -> Unit,
    onIncreaseCm: () -> Unit,
    onToggleMirror: () -> Unit,
    onRotate90: () -> Unit,
    onPrintDirect: () -> Unit,
    onSavePdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = PolaUtiColors.CardWhite,
        border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tambah Motif ke Draft Kertas Ini",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = PolaUtiColors.InkPrimary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableProjects.forEach { project ->
                            val bmp = thumbnailBitmaps[project.id]
                            val img = remember(bmp) { bmp?.asImageBitmap() }
                            Surface(
                                onClick = { onAddMotif(project) },
                                modifier = Modifier.width(82.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = PolaUtiColors.SurfaceMuted,
                                border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (img != null) {
                                            Image(
                                                bitmap = img,
                                                contentDescription = project.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Fit,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "+ ${project.title}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PolaUtiColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PolaUtiColors.SurfaceMuted,
                    border = BorderStroke(2.dp, PolaUtiColors.BorderStrong),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (selectedItem == null) {
                            Text(
                                text = "Ketuk motif di kertas A4 untuk mengatur ukuran & posisinya.",
                                fontSize = 14.sp,
                                color = PolaUtiColors.InkSecondary,
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "MOTIF DIPILIH DI KERTAS",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PolaUtiColors.InkSecondary,
                                    )
                                    Text(
                                        text = selectedItem.title,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PolaUtiColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRemoveSelected,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PolaUtiColors.DangerBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = PolaUtiColors.DangerBg,
                                        contentColor = PolaUtiColors.DangerInk,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Hapus", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "TAMPILAN MOTIF INI",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PolaUtiColors.InkSecondary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PrintModeChoiceButton(
                                        label = "Garis Pola",
                                        selected = selectedItem.contentMode == PrintContentMode.LINE,
                                        onClick = { onSelectItemContentMode(PrintContentMode.LINE) },
                                        icon = { Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    PrintModeChoiceButton(
                                        label = "Foto Asli",
                                        selected = selectedItem.contentMode == PrintContentMode.ORIGINAL,
                                        onClick = { onSelectItemContentMode(PrintContentMode.ORIGINAL) },
                                        icon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, PolaUtiColors.BorderStrong),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    OutlinedButton(
                                        onClick = onDecreaseCm,
                                        modifier = Modifier.size(46.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Perkecil cetak")
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("LEBAR CETAK", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = PolaUtiColors.InkSecondary)
                                        Text(
                                            text = formatCm(selectedItem.widthCm),
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = PolaUtiColors.BotanicalGreen,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onIncreaseCm,
                                        modifier = Modifier.size(46.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Perbesar cetak")
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onToggleMirror,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(11.dp),
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (selectedItem.isMirrored) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderStrong,
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selectedItem.isMirrored) PolaUtiColors.BotanicalGreenSoft else Color.White,
                                        contentColor = if (selectedItem.isMirrored) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkPrimary,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (selectedItem.isMirrored) "Mirror: Aktif" else "Mirror: Mati",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRotate90,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(11.dp),
                                    border = BorderStroke(1.5.dp, PolaUtiColors.BorderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Putar 90°", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = PolaUtiColors.BotanicalGreenSoft,
                    border = BorderStroke(1.dp, PolaUtiColors.BotanicalGreenBorder),
                ) {
                    Text(
                        text = "Total di kertas A4 ini: $totalCount motif. Pastikan garis cek 5 cm di pojok kiri bawah tepat 5 cm saat dicetak.",
                        modifier = Modifier.padding(10.dp),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = PolaUtiColors.BotanicalGreenDark,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onPrintDirect,
                    enabled = !isExporting && totalCount > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PolaUtiColors.BotanicalGreen,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cetak Langsung", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSavePdf,
                    enabled = !isExporting && totalCount > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(2.dp, PolaUtiColors.BotanicalGreen),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = PolaUtiColors.BotanicalGreen,
                    ),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan PDF", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PrintModeChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PolaUtiColors.BotanicalGreen else PolaUtiColors.SurfaceMuted,
        border = BorderStroke(
            width = if (selected) 0.dp else 1.5.dp,
            color = if (selected) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderStrong,
        ),
        contentColor = if (selected) Color.White else PolaUtiColors.InkPrimary,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            icon()
            Spacer(Modifier.width(6.dp))
            Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
