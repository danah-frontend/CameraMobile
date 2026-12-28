package com.mdxam.cameramobile.presentation.screens.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.collections.mutableListOf

@Composable
fun CameraScreen(
    viewModel: CameraViewModel = hiltViewModel()
) {
    val state = viewModel.state.collectAsStateWithLifecycle()

    val context = LocalContext.current

    val activity = LocalActivity.current

    val cameraSession = remember(context) {
        CameraSession(context)
    }

    val hasCameraPermission = remember {
        mutableStateOf(
            hasPermission(context, Manifest.permission.CAMERA)
        )
    }

    val permissionDenied = rememberSaveable {
        mutableStateOf(false)
    }



    val hasAudioPermission = remember {
        mutableStateOf(
            hasPermission(context, Manifest.permission.RECORD_AUDIO)
        )
    }

    // Запрос разрешения камеры
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission.value = granted
        permissionDenied.value = !granted
    }

    // Запрос разрешения микрофона
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission.value = granted
    }
    // Повторная проверка разрешений при возвращении в приложение
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {

        hasCameraPermission.value = hasPermission(
            context,
            Manifest.permission.CAMERA
        )

        hasAudioPermission.value = hasPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        )
    }

    // Проверка доступа к камере
    if (hasCameraPermission.value) {

        // Подключение CameraSession

        // Предварительный просмотр камеры

        // Элементы управления камерой

    } else {

        val showSettings = permissionDenied.value &&
                activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.CAMERA
                )
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )

        context.startActivity(intent)

    }

}

private fun hasPermission(
    context: Context,
    permission: String
): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        permission
    ) == PackageManager.PERMISSION_GRANTED
}