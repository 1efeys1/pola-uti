package com.polauti.app.ui.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

fun requiredStartupPermissions(): List<String> = buildList {
    add(Manifest.permission.CAMERA)
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            add(Manifest.permission.READ_MEDIA_IMAGES)
            add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            add(Manifest.permission.READ_MEDIA_IMAGES)
        }
        else -> {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
        add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
}

fun hasMissingStartupPermissions(context: Context): Boolean {
    fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    val cameraGranted = isGranted(Manifest.permission.CAMERA)
    val mediaGranted = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            isGranted(Manifest.permission.READ_MEDIA_IMAGES) ||
                isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            isGranted(Manifest.permission.READ_MEDIA_IMAGES)
        }
        else -> {
            isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    val writeGranted = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
        isGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    } else {
        true
    }
    return !cameraGranted || !mediaGranted || !writeGranted
}

@Composable
fun StartupPermissionRequester() {
    val context = LocalContext.current
    var askedThisSession by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    LaunchedEffect(Unit) {
        if (!askedThisSession && hasMissingStartupPermissions(context)) {
            askedThisSession = true
            launcher.launch(requiredStartupPermissions().toTypedArray())
        }
    }
}
