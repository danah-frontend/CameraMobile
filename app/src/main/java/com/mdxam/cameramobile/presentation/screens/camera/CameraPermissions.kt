package com.mdxam.cameramobile.presentation.screens.camera

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.mdxam.cameramobile.R
import com.mdxam.cameramobile.presentation.screens.camera.components.CameraPermissionContent

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun Activity?.needsSettings(permission: String, denied: Boolean): Boolean =
    denied && this != null && !ActivityCompat.shouldShowRequestPermissionRationale(this, permission)

private fun Context.openSettings(onFailure: () -> Unit) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null)
    )
    try {
        startActivity(intent)
    } catch (_: RuntimeException) {
        onFailure()
    }
}

@Composable
internal fun CameraAccess(
    onOpenGallery: () -> Unit,
    onSettingsError: () -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permission = Manifest.permission.CAMERA
    val allowed = remember { mutableStateOf(context.hasPermission(permission)) }
    val denied = rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed.value = granted
        denied.value = !granted
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowed.value = context.hasPermission(permission)
        if (allowed.value) denied.value = false
    }

    if (allowed.value) {
        content()
    } else {
        CameraPermissionContent(
            permissionDenied = denied.value,
            showSettings = activity.needsSettings(permission, denied.value),
            onRequestPermission = { launcher.launch(permission) },
            onOpenSettings = { context.openSettings(onSettingsError) },
            onOpenGallery = onOpenGallery
        )
    }
}

// Запрашиваем микрофон только при попытке начать видео.
// После отказа пользователь сам решает, начинать ли запись без звука.
@Composable
internal fun rememberVideoRequest(
    onSettingsError: () -> Unit,
    onStart: (Boolean) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permission = Manifest.permission.RECORD_AUDIO
    val denied = rememberSaveable { mutableStateOf(false) }
    val showDialog = rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied.value = !granted
        if (granted) onStart(true) else showDialog.value = true
    }

    if (showDialog.value) {
        val settings = activity.needsSettings(permission, denied.value)
        AlertDialog(
            onDismissRequest = { showDialog.value = false },
            title = { Text(stringResource(R.string.permission_microphone_denied), fontSize = 21.sp) },
            text = { Text(stringResource(R.string.permission_microphone_description), fontSize = 16.sp) },
            confirmButton = {
                TextButton(onClick = {
                    showDialog.value = false
                    onStart(false)
                }) {
                    Text(stringResource(R.string.permission_microphone_continue), fontSize = 15.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDialog.value = false
                    if (settings) context.openSettings(onSettingsError) else launcher.launch(permission)
                }) {
                    val label = if (settings) R.string.permission_open_settings else R.string.common_allow
                    Text(stringResource(label), fontSize = 15.sp)
                }
            }
        )
    }

    return {
        when {
            context.hasPermission(permission) -> onStart(true)
            denied.value -> showDialog.value = true
            else -> launcher.launch(permission)
        }
    }
}
