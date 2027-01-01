package com.polauti.app.ui.importing

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.polauti.app.ui.theme.PolaUtiColors
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ImportPatternScreen(
    viewModel: ImportPatternViewModel,
    onBack: () -> Unit,
    onProjectCreated: (Long) -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.loadImageFromUri(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val path = pendingCameraPath
        pendingCameraPath = null
        if (success && !path.isNullOrBlank()) {
            viewModel.loadImageFromFile(File(path))
        }
    }

    fun launchCameraNow() {
        val file = createTempCameraFile(context)
        pendingCameraPath = file.absolutePath
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCameraNow()
        }
    }

    fun openGallery() {
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    fun openCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraNow()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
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
                    Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kembali", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Tambah Pola Baru",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = PolaUtiColors.InkPrimary,
                    )
                    Text(
                        text = "Pilih foto, lalu potong & putar pas di motifnya",
                        fontSize = 13.sp,
                        color = PolaUtiColors.InkSecondary,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = ::openGallery,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, PolaUtiColors.BotanicalGreenBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PolaUtiColors.BotanicalGreenSoft,
                            contentColor = PolaUtiColors.BotanicalGreenDark,
                        ),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Galeri", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = ::openCamera,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, PolaUtiColors.BorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PolaUtiColors.SurfaceMuted,
                            contentColor = PolaUtiColors.InkPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kamera", fontSize = 14.sp, fontWeight = FontWeight.Bold)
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

        if (state.errorMessage != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = PolaUtiColors.DangerBg,
                border = BorderStroke(1.dp, PolaUtiColors.DangerBorder),
            ) {
                Text(
                    text = state.errorMessage.orEmpty(),
                    modifier = Modifier.padding(12.dp),
                    color = PolaUtiColors.DangerInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(16.dp),
        ) {
            val isLandscape = maxWidth >= 680.dp

            val cropPane: @Composable (Modifier) -> Unit = { paneModifier ->
                Box(
                    modifier = paneModifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(PolaUtiColors.CropBackdrop),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = state.previewBitmap
                    if (bmp == null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text(
                                text = "Pilih sumber foto sulaman",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Button(
                                    onClick = ::openGallery,
                                    modifier = Modifier
                                        .width(200.dp)
                                        .height(74.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PolaUtiColors.BotanicalGreen,
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("Dari Galeri", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = ::openCamera,
                                    modifier = Modifier
                                        .width(200.dp)
                                        .height(74.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PolaUtiColors.CardWhite,
                                        contentColor = PolaUtiColors.InkPrimary,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("Foto Kamera", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        CropWorkspace(
                            bitmap = bmp,
                            angleDeg = state.angleDeg,
                            cropRect = state.cropRect,
                            onCropRectChange = viewModel::updateCropRect,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    if (state.isConverting) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(54.dp),
                                    color = Color.White,
                                    strokeWidth = 5.dp,
                                )
                                Text(
                                    text = "Sedang membuat garis pola...",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Proses offline di tablet ini (sekitar 2–4 detik)",
                                    fontSize = 14.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            val controlsCard: @Composable (Modifier) -> Unit = { cardModifier ->
                Surface(
                    modifier = cardModifier,
                    shape = RoundedCornerShape(18.dp),
                    color = PolaUtiColors.CardWhite,
                    border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = isLandscape)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Nama Pola (Opsional)",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PolaUtiColors.InkPrimary,
                                )
                                OutlinedTextField(
                                    value = state.title,
                                    onValueChange = viewModel::updateTitle,
                                    placeholder = { Text("Contoh: Bunga Pink Linen") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Putar Foto",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PolaUtiColors.InkPrimary,
                                    )
                                    Text(
                                        text = "${state.angleDeg.roundToInt()}°",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PolaUtiColors.BotanicalGreen,
                                    )
                                }
                                Slider(
                                    value = state.angleDeg,
                                    onValueChange = viewModel::updateAngle,
                                    valueRange = -45f..45f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = PolaUtiColors.BotanicalGreen,
                                        activeTrackColor = PolaUtiColors.BotanicalGreen,
                                    ),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.stepAngle(-15f) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
                                    ) {
                                        Icon(Icons.Rounded.RotateLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("15°", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.updateAngle(0f) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
                                    ) {
                                        Text("Reset 0°", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.stepAngle(15f) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.5.dp, PolaUtiColors.BorderWarm),
                                    ) {
                                        Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("15°", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PolaUtiColors.BotanicalGreenSoft,
                                border = BorderStroke(1.dp, PolaUtiColors.BotanicalGreenBorder),
                            ) {
                                Text(
                                    text = "Tips: Geser 4 titik hijau di sudut kotak untuk memotong pas di motifnya, lalu tekan tombol hijau di bawah.",
                                    modifier = Modifier.padding(12.dp),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = PolaUtiColors.BotanicalGreenDark,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = { viewModel.convertAndSave(onProjectCreated) },
                            enabled = state.previewBitmap != null && !state.isConverting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PolaUtiColors.BotanicalGreen,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Buat Garis Pola", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    cropPane(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    controlsCard(
                        Modifier
                            .width(320.dp)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    cropPane(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                    controlsCard(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                    )
                }
            }
        }
    }
}

private fun createTempCameraFile(context: Context): File {
    val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
    return File(dir, "capture_${System.currentTimeMillis()}.jpg")
}
