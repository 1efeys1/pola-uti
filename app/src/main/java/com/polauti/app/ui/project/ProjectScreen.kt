package com.polauti.app.ui.project

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.polauti.app.ui.components.formatCm
import com.polauti.app.ui.theme.PolaUtiColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ProjectScreen(
    viewModel: ProjectViewModel,
    onBackToGallery: () -> Unit,
    onOpenPrintA4: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var stageWidthPx by remember { mutableStateOf(0f) }
    var stageHeightPx by remember { mutableStateOf(0f) }
    var brushIndicatorPos by remember { mutableStateOf<Offset?>(null) }
    var lockToastMessage by remember { mutableStateOf<String?>(null) }

    fun flashLockToast(msg: String) {
        scope.launch {
            lockToastMessage = msg
            delay(1_800L)
            if (lockToastMessage == msg) lockToastMessage = null
        }
    }

    // Preserve exact viewport dimensions by keeping system bars untouched during lock mode.
    DisposableEffect(state.isLocked, activity) {
        if (activity != null && state.isLocked) {
            val prevOrientation = activity.requestedOrientation
            val prevAttrs = WindowManager.LayoutParams().apply { copyFrom(activity.window.attributes) }
            val hadKeepScreenOn = (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity.window.attributes = activity.window.attributes.apply {
                screenBrightness = 1.0f
            }
            onDispose {
                activity.requestedOrientation = prevOrientation
                if (!hadKeepScreenOn) {
                    activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                activity.window.attributes = activity.window.attributes.apply {
                    screenBrightness = prevAttrs.screenBrightness
                }
            }
        } else {
            onDispose {}
        }
    }

    BackHandler(enabled = state.isLocked) {
        flashLockToast("Tahan tombol Buka Kunci 2 detik untuk keluar mode jiplak")
    }

    val latestState by rememberUpdatedState(state)
    val latestStageW by rememberUpdatedState(stageWidthPx)
    val latestStageH by rememberUpdatedState(stageHeightPx)

    if (state.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = PolaUtiColors.BotanicalGreen)
                Text("Membuka pola...", fontSize = 16.sp, color = PolaUtiColors.InkSecondary)
            }
        }
        return
    }

    val project = state.project
    if (state.notFound || project == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PolaUtiColors.WarmLinen),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Pola tidak ditemukan", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Button(onClick = onBackToGallery) {
                    Text("Kembali ke Galeri")
                }
            }
        }
        return
    }

    val originalImg = remember(state.originalBitmap) { state.originalBitmap?.asImageBitmap() }
    val patternMatrix = remember { android.graphics.Matrix() }
    val baseBitmapPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    }
    val drawStrokePaint = remember { PatternLayerRasterizer.createInkStrokePaint() }
    val drawFillPaint = remember { PatternLayerRasterizer.createInkFillPaint() }
    val clearStrokePaint = remember { PatternLayerRasterizer.createClearStrokePaint() }
    val clearFillPaint = remember { PatternLayerRasterizer.createClearFillPaint() }

    val safeInsets = WindowInsets.safeDrawing.asPaddingValues()
    val topSafeInset = safeInsets.calculateTopPadding()
    val bottomSafeInset = safeInsets.calculateBottomPadding()
    val topBarTotalOffset = topSafeInset + 56.dp
    val bottomBarTotalOffset = bottomSafeInset + 68.dp

    // ZERO-SHIFT ROOT: fixed full-screen Box where every chrome control is a floating overlay.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .onSizeChanged {
                stageWidthPx = it.width.toFloat()
                stageHeightPx = it.height.toFloat()
            },
    ) {
        // LAYER 0: Fixed full-screen pattern canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(project.id) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val st = latestState
                        if (st.isLocked) {
                            flashLockToast("Layar sedang terkunci biar posisi & ukuran tidak bergeser")
                            do {
                                val ev = awaitPointerEvent()
                            } while (ev.changes.any { it.pressed })
                            return@awaitEachGesture
                        }

                        var manualTool = !st.isLocked &&
                            (st.canvasTool == CanvasTool.DRAW || st.canvasTool == CanvasTool.ERASE) &&
                            st.viewMode != PatternViewMode.PHOTO
                        val isDrawInk = st.canvasTool == CanvasTool.DRAW
                        val pInit = st.project ?: return@awaitEachGesture

                        if (manualTool && st.baseWidth > 0 && st.baseHeight > 0) {
                            val activeDiameterDp = if (isDrawInk) {
                                st.penDiameterDp
                            } else {
                                st.eraserDiameterDp
                            }
                            val screenRadiusPx = with(density) { (activeDiameterDp / 2f).dp.toPx() }
                            val patternW = (pInit.widthCm * st.pxPerCm).coerceAtLeast(1f)
                            val bmpRadius = PatternTransformMath.screenBrushRadiusToBitmapPx(
                                screenRadiusPx = screenRadiusPx,
                                patternWidthPx = patternW,
                                bitmapWidth = st.baseWidth,
                            )
                            val pt = PatternTransformMath.screenToBitmapPixel(
                                screenX = firstDown.position.x,
                                screenY = firstDown.position.y,
                                stageWidth = latestStageW,
                                stageHeight = latestStageH,
                                panX = pInit.panX,
                                panY = pInit.panY,
                                widthCm = pInit.widthCm,
                                aspectRatio = pInit.aspectRatio,
                                pxPerCm = st.pxPerCm,
                                rotationDeg = pInit.rotationDeg,
                                isMirrored = pInit.isMirrored,
                                bitmapWidth = st.baseWidth,
                                bitmapHeight = st.baseHeight,
                            )
                            viewModel.beginManualStroke(pt, bmpRadius, isDrawInk = isDrawInk)
                            brushIndicatorPos = firstDown.position
                        }

                        var multiTouchActive = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                if (manualTool && !multiTouchActive) {
                                    viewModel.endManualStroke()
                                }
                                brushIndicatorPos = null
                                break
                            }

                            val cur = latestState
                            val curProject = cur.project ?: continue

                            if (pressed.size >= 2) {
                                if (manualTool && !multiTouchActive) {
                                    viewModel.cancelManualStroke()
                                    manualTool = false
                                    brushIndicatorPos = null
                                }
                                multiTouchActive = true
                                val pan = event.calculatePan()
                                val zoom = event.calculateZoom()
                                if (pan != Offset.Zero || abs(zoom - 1f) > 0.001f) {
                                    viewModel.applyPanAndZoom(pan.x, pan.y, zoom)
                                }
                                event.changes.forEach { it.consume() }
                            } else if (manualTool && !multiTouchActive) {
                                val change = pressed.first()
                                if (cur.baseWidth > 0 && cur.baseHeight > 0) {
                                    val activeDiameterDp = if (isDrawInk) {
                                        cur.penDiameterDp
                                    } else {
                                        cur.eraserDiameterDp
                                    }
                                    val screenRadiusPx = with(density) { (activeDiameterDp / 2f).dp.toPx() }
                                    val patternW = (curProject.widthCm * cur.pxPerCm).coerceAtLeast(1f)
                                    val bmpRadius = PatternTransformMath.screenBrushRadiusToBitmapPx(
                                        screenRadiusPx = screenRadiusPx,
                                        patternWidthPx = patternW,
                                        bitmapWidth = cur.baseWidth,
                                    )
                                    val pt = PatternTransformMath.screenToBitmapPixel(
                                        screenX = change.position.x,
                                        screenY = change.position.y,
                                        stageWidth = latestStageW,
                                        stageHeight = latestStageH,
                                        panX = curProject.panX,
                                        panY = curProject.panY,
                                        widthCm = curProject.widthCm,
                                        aspectRatio = curProject.aspectRatio,
                                        pxPerCm = cur.pxPerCm,
                                        rotationDeg = curProject.rotationDeg,
                                        isMirrored = curProject.isMirrored,
                                        bitmapWidth = cur.baseWidth,
                                        bitmapHeight = cur.baseHeight,
                                    )
                                    viewModel.continueManualStroke(pt, bmpRadius, isDrawInk = isDrawInk)
                                    brushIndicatorPos = change.position
                                }
                                change.consume()
                            } else {
                                val pan = event.calculatePan()
                                if (pan != Offset.Zero) {
                                    viewModel.applyPan(pan.x, pan.y)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val revisionRead = state.lineRevision
                if (revisionRead < 0) return@Canvas

                val wPx = (project.widthCm * state.pxPerCm).coerceAtLeast(1f)
                val hPx = (wPx / project.aspectRatio.coerceAtLeast(0.05f)).coerceAtLeast(1f)
                val cx = size.width / 2f + project.panX
                val cy = size.height / 2f + project.panY
                val dstOffset = IntOffset((-wPx / 2f).roundToInt(), (-hPx / 2f).roundToInt())
                val dstSize = IntSize(wPx.roundToInt(), hPx.roundToInt())

                if ((state.viewMode == PatternViewMode.PHOTO || state.viewMode == PatternViewMode.BLEND) && originalImg != null) {
                    translate(left = cx, top = cy) {
                        rotate(degrees = project.rotationDeg, pivot = Offset.Zero) {
                            scale(
                                scaleX = if (project.isMirrored) -1f else 1f,
                                scaleY = 1f,
                                pivot = Offset.Zero,
                            ) {
                                drawImage(
                                    image = originalImg,
                                    dstOffset = dstOffset,
                                    dstSize = dstSize,
                                    alpha = if (state.viewMode == PatternViewMode.BLEND) project.blendOpacity else 1f,
                                )
                            }
                        }
                    }
                }

                if (state.viewMode != PatternViewMode.PHOTO && state.baseWidth > 0 && state.baseHeight > 0) {
                    patternMatrix.reset()
                    patternMatrix.postTranslate(-state.baseWidth / 2f, -state.baseHeight / 2f)
                    val sx = wPx / state.baseWidth.toFloat()
                    val sy = hPx / state.baseHeight.toFloat()
                    patternMatrix.postScale(if (project.isMirrored) -sx else sx, sy)
                    patternMatrix.postRotate(project.rotationDeg)
                    patternMatrix.postTranslate(cx, cy)

                    drawIntoCanvas { canvas ->
                        val nc = canvas.nativeCanvas
                        for (layer in state.layers) {
                            if (!layer.isVisible) continue
                            val activeForLayer = state.activeStroke?.takeIf { it.layerId == layer.id }?.stroke
                            val needsOffscreen = layer.hasEraseStrokes || (activeForLayer != null && !activeForLayer.isDrawInk)
                            // Isolate CLEAR strokes to their own layer buffer so lower layers stay intact.
                            val saveCount = if (needsOffscreen) {
                                nc.saveLayer(0f, 0f, size.width, size.height, null)
                            } else {
                                nc.save()
                            }
                            nc.concat(patternMatrix)
                            val baseBmp = state.transparentBaseInkBitmap
                            if (layer.isBase && baseBmp != null) {
                                nc.drawBitmap(baseBmp, 0f, 0f, baseBitmapPaint)
                            }
                            PatternLayerRasterizer.drawStrokeListOnCanvas(
                                canvas = nc,
                                strokes = layer.strokes,
                                activeStroke = activeForLayer,
                                drawStrokePaint = drawStrokePaint,
                                drawFillPaint = drawFillPaint,
                                clearStrokePaint = clearStrokePaint,
                                clearFillPaint = clearFillPaint,
                            )
                            nc.restoreToCount(saveCount)
                        }
                    }
                }

                val indicator = brushIndicatorPos
                if (indicator != null && !state.isLocked &&
                    (state.canvasTool == CanvasTool.DRAW || state.canvasTool == CanvasTool.ERASE) &&
                    state.viewMode != PatternViewMode.PHOTO
                ) {
                    val isDraw = state.canvasTool == CanvasTool.DRAW
                    val diameterDp = if (isDraw) {
                        state.penDiameterDp.coerceAtLeast(8f)
                    } else {
                        state.eraserDiameterDp
                    }
                    val radiusPx = (diameterDp / 2f).dp.toPx()
                    drawCircle(
                        color = if (isDraw) {
                            PolaUtiColors.InkPrimary.copy(alpha = 0.75f)
                        } else {
                            PolaUtiColors.BotanicalGreen.copy(alpha = 0.7f)
                        },
                        radius = radiusPx,
                        center = indicator,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
        }

        // Fixed cm rulers overlay (hidden while locked, zero layout shift on canvas)
        if (!state.isLocked) {
            FixedCmRulers(
                pxPerCm = state.pxPerCm,
                topBarOffset = topBarTotalOffset,
            )
        }

        // Quick recenter button shown only when pattern is moved away from center
        val movedOffCenter = abs(project.panX) > 12f || abs(project.panY) > 12f
        if (movedOffCenter && !state.isLocked) {
            OutlinedButton(
                onClick = viewModel::recenter,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topBarTotalOffset + 36.dp, end = if (state.isRefineOpen) 298.dp else 86.dp)
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.dp, PolaUtiColors.BorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White.copy(alpha = 0.96f),
                    contentColor = PolaUtiColors.InkPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ke Tengah", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!state.isLocked) {
            // LAYER 1: Floating single-row top bar
            ProjectTopBar(
                title = project.title,
                isFavorite = project.isFavorite,
                isDone = project.isDone,
                isRefineOpen = state.isRefineOpen,
                viewMode = state.viewMode,
                onBack = {
                    viewModel.flushSave()
                    onBackToGallery()
                },
                onRenameClick = viewModel::openRenameDialog,
                onToggleFavorite = viewModel::toggleFavorite,
                onToggleDone = viewModel::toggleDone,
                onToggleRefine = { viewModel.toggleRefineSidebar() },
                onOpenPrint = {
                    viewModel.flushSave()
                    onOpenPrintA4(project.id)
                },
                onSelectViewMode = viewModel::setViewMode,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // Floating Blend Opacity pill
            if (state.viewMode == PatternViewMode.BLEND) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topBarTotalOffset + 34.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(2.dp, PolaUtiColors.BorderWarm),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Warna Foto:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PolaUtiColors.InkPrimary)
                        Slider(
                            value = project.blendOpacity,
                            onValueChange = viewModel::setBlendOpacity,
                            valueRange = 0.15f..0.80f,
                            modifier = Modifier.width(190.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = PolaUtiColors.BotanicalGreen,
                                activeTrackColor = PolaUtiColors.BotanicalGreen,
                            ),
                        )
                        Text(
                            text = "${(project.blendOpacity * 100f).roundToInt()}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.BotanicalGreen,
                            modifier = Modifier.width(38.dp),
                        )
                    }
                }
            }

            // LAYER 2: Floating right sidebar Rapikan or compact quick tool dock
            if (state.isRefineOpen) {
                RefineSidebar(
                    canvasTool = state.canvasTool,
                    thickness = project.thickness,
                    penDiameterDp = state.penDiameterDp,
                    eraserDiameterDp = state.eraserDiameterDp,
                    layers = state.layers,
                    activeLayerId = state.activeLayerId,
                    canUndo = state.canUndo,
                    onSelectTool = viewModel::setCanvasTool,
                    onThicknessChange = viewModel::updateThickness,
                    onPenDiameterChange = viewModel::setPenDiameterDp,
                    onEraserDiameterChange = viewModel::setEraserDiameterDp,
                    onAddLayer = viewModel::addLayer,
                    onSelectLayer = viewModel::selectLayer,
                    onToggleLayerVisibility = viewModel::toggleLayerVisibility,
                    onMoveLayerUp = viewModel::moveLayerUp,
                    onMoveLayerDown = viewModel::moveLayerDown,
                    onRenameLayer = viewModel::openRenameLayerDialog,
                    onDeleteLayer = viewModel::deleteLayer,
                    onUndo = viewModel::undoErase,
                    onReset = viewModel::requestResetRefine,
                    onClose = { viewModel.toggleRefineSidebar(false) },
                    onFinish = viewModel::finishRefine,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topBarTotalOffset, bottom = bottomBarTotalOffset),
                )
            } else {
                RefineQuickDock(
                    canvasTool = state.canvasTool,
                    canUndo = state.canUndo,
                    onSelectTool = viewModel::setCanvasTool,
                    onUndo = viewModel::undoErase,
                    onOpenPanel = {
                        viewModel.toggleRefineSidebar(forceOpen = true, selectDrawIfIdle = false)
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(
                            top = topBarTotalOffset + 8.dp,
                            bottom = bottomBarTotalOffset + 8.dp,
                            end = 10.dp,
                        ),
                )
            }

            // Floating Rotate pill above bottom bar
            if (state.showRotateBar) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomBarTotalOffset + 10.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(2.dp, PolaUtiColors.BorderWarm),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Putar:", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = { viewModel.stepRotationDeg(-90f) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.RotateLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("90°", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = project.rotationDeg,
                            onValueChange = viewModel::setRotationDeg,
                            valueRange = -180f..180f,
                            modifier = Modifier.width(180.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = PolaUtiColors.BotanicalGreen,
                                activeTrackColor = PolaUtiColors.BotanicalGreen,
                            ),
                        )
                        Text(
                            text = "${project.rotationDeg.roundToInt()}°",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PolaUtiColors.BotanicalGreen,
                            modifier = Modifier.width(42.dp),
                        )
                        OutlinedButton(
                            onClick = { viewModel.stepRotationDeg(90f) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("90°", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { viewModel.setRotationDeg(0f) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("0°", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // LAYER 3: Floating bottom control bar
            ProjectBottomBar(
                widthCm = project.widthCm,
                isMirrored = project.isMirrored,
                showRotateBar = state.showRotateBar,
                onDecreaseCm = { viewModel.stepWidthCm(-0.5f) },
                onIncreaseCm = { viewModel.stepWidthCm(0.5f) },
                onToggleMirror = viewModel::toggleMirror,
                onToggleRotateBar = viewModel::toggleRotateBar,
                onLockScreen = viewModel::enterLockMode,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            // LAYER 4: Mode Jiplak Terkunci — only ONE control on screen
            HoldToUnlockButton(
                onUnlocked = viewModel::exitLockMode,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(20.dp),
            )
        }

        // Soft toast when touching locked canvas or pressing back while locked
        val toastText = lockToastMessage
        if (toastText != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 102.dp, start = 24.dp, end = 24.dp),
                shape = RoundedCornerShape(12.dp),
                color = PolaUtiColors.InkPrimary.copy(alpha = 0.90f),
                shadowElevation = 8.dp,
            ) {
                Text(
                    text = toastText,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }
    }

    if (state.showRenameDialog) {
        RenamePatternDialog(
            initialTitle = project.title,
            onDismiss = viewModel::closeRenameDialog,
            onSave = viewModel::rename,
        )
    }

    val layerToRename = state.renameLayerTarget
    if (layerToRename != null) {
        RenameTextDialog(
            dialogTitle = "Ubah Nama Layer",
            label = "Nama Layer",
            initialText = layerToRename.name,
            onDismiss = viewModel::closeRenameLayerDialog,
            onSave = { newName -> viewModel.renameLayer(layerToRename.id, newName) },
        )
    }

    if (state.showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissResetConfirm,
            title = { Text("Reset semua layer & coretan?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Semua layer tambahan dan coretan manual akan dihapus, dan ketebalan pola dasar dikembalikan ke normal.")
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmResetRefine,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PolaUtiColors.DangerInk,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Ya, Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissResetConfirm) {
                    Text("Batal", fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun ProjectTopBar(
    title: String,
    isFavorite: Boolean,
    isDone: Boolean,
    isRefineOpen: Boolean,
    viewMode: PatternViewMode,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDone: () -> Unit,
    onToggleRefine: () -> Unit,
    onOpenPrint: () -> Unit,
    onSelectViewMode: (PatternViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .height(56.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.5.dp, PolaUtiColors.BorderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PolaUtiColors.SurfaceMuted,
                        contentColor = PolaUtiColors.InkPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Galeri", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .widthIn(max = 185.dp)
                        .clickable(onClick = onRenameClick)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = PolaUtiColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Ubah nama",
                        tint = PolaUtiColors.InkSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }

                OutlinedButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (isFavorite) PolaUtiColors.FavoriteBorder else PolaUtiColors.BorderWarm,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isFavorite) PolaUtiColors.FavoriteBg else PolaUtiColors.SurfaceMuted,
                        contentColor = if (isFavorite) PolaUtiColors.FavoriteInk else PolaUtiColors.InkSecondary,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Favorit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onToggleDone,
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (isDone) PolaUtiColors.DoneBorder else PolaUtiColors.BorderWarm,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isDone) PolaUtiColors.DoneBg else PolaUtiColors.SurfaceMuted,
                        contentColor = if (isDone) PolaUtiColors.DoneInk else PolaUtiColors.InkSecondary,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Selesai", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onToggleRefine,
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(
                        width = if (isRefineOpen) 2.dp else 1.5.dp,
                        color = if (isRefineOpen) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderStrong,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isRefineOpen) PolaUtiColors.BotanicalGreenSoft else PolaUtiColors.SurfaceMuted,
                        contentColor = if (isRefineOpen) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Rapikan", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onOpenPrint,
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PolaUtiColors.PrintSlate,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Cetak A4", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = PolaUtiColors.SurfaceBar,
                    border = BorderStroke(1.dp, PolaUtiColors.BorderWarm),
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        ViewModeChip("Garis", viewMode == PatternViewMode.LINE) {
                            onSelectViewMode(PatternViewMode.LINE)
                        }
                        ViewModeChip("Campur", viewMode == PatternViewMode.BLEND) {
                            onSelectViewMode(PatternViewMode.BLEND)
                        }
                        ViewModeChip("Foto", viewMode == PatternViewMode.PHOTO) {
                            onSelectViewMode(PatternViewMode.PHOTO)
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
        }
    }
}

@Composable
private fun ViewModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(34.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) PolaUtiColors.BotanicalGreen else Color.Transparent,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else PolaUtiColors.InkPrimary,
            )
        }
    }
}

@Composable
private fun ProjectBottomBar(
    widthCm: Float,
    isMirrored: Boolean,
    showRotateBar: Boolean,
    onDecreaseCm: () -> Unit,
    onIncreaseCm: () -> Unit,
    onToggleMirror: () -> Unit,
    onToggleRotateBar: () -> Unit,
    onLockScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PolaUtiColors.BorderWarm),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .height(68.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PolaUtiColors.SurfaceMuted,
                    border = BorderStroke(2.dp, PolaUtiColors.BorderStrong),
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDecreaseCm,
                            modifier = Modifier.size(44.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, PolaUtiColors.BorderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Kurangi lebar")
                        }
                        Column(
                            modifier = Modifier.widthIn(min = 104.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "UKURAN LEBAR",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PolaUtiColors.InkSecondary,
                            )
                            Text(
                                text = formatCm(widthCm),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PolaUtiColors.BotanicalGreen,
                            )
                        }
                        OutlinedButton(
                            onClick = onIncreaseCm,
                            modifier = Modifier.size(44.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, PolaUtiColors.BorderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Tambah lebar")
                        }
                    }
                }

                OutlinedButton(
                    onClick = onToggleMirror,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isMirrored) 2.dp else 1.5.dp,
                        color = if (isMirrored) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderStrong,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isMirrored) PolaUtiColors.BotanicalGreenSoft else PolaUtiColors.SurfaceMuted,
                        contentColor = if (isMirrored) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkPrimary,
                    ),
                ) {
                    Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Balik (Mirror)", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onToggleRotateBar,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (showRotateBar) 2.dp else 1.5.dp,
                        color = if (showRotateBar) PolaUtiColors.BotanicalGreen else PolaUtiColors.BorderStrong,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (showRotateBar) PolaUtiColors.BotanicalGreenSoft else PolaUtiColors.SurfaceMuted,
                        contentColor = if (showRotateBar) PolaUtiColors.BotanicalGreenDark else PolaUtiColors.InkPrimary,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Putar", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onLockScreen,
                    modifier = Modifier.height(50.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PolaUtiColors.Terracotta,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kunci Layar (Jiplak)", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun RenamePatternDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    RenameTextDialog(
        dialogTitle = "Ubah Nama Pola",
        label = "Nama Pola",
        initialText = initialTitle,
        onDismiss = onDismiss,
        onSave = onSave,
    )
}

@Composable
private fun RenameTextDialog(
    dialogTitle: String,
    label: String,
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = PolaUtiColors.BotanicalGreen),
            ) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", fontWeight = FontWeight.Bold)
            }
        },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
