package com.mdxam.cameramobile.presentation.screens.camera

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.mdxam.cameramobile.di.CameraSessionEntryPoint
import com.mdxam.cameramobile.presentation.screens.camera.components.ObserveCameraRotation
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun CameraScreen(
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CameraViewModel = hiltViewModel()
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val owner = LocalLifecycleOwner.current
    val snackbar = remember { SnackbarHostState() }
    val message = state.messages.firstOrNull()

    // Сообщение о результате фонового сохранения ждёт возвращения на экран.
    if (message != null) {
        val text = stringResource(message.message.textRes)
        LaunchedEffect(owner, message.id, text) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                snackbar.showSnackbar(text)
                viewModel.processCommand(CameraCommand.MessageShown(message.id))
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        CameraAccess(
            onOpenGallery = onOpenGallery,
            onSettingsError = { viewModel.processCommand(CameraCommand.ShowMessage(CameraMessage.UNKNOWN_ERROR)) }
        ) {
            ActiveCamera(state, viewModel, onOpenGallery)
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter)
                .safeDrawingPadding().padding(bottom = 104.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                actionColor = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ActiveCamera(
    state: CameraScreenState,
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val retry = remember { mutableIntStateOf(0) }
    val session = remember(context, owner, retry.intValue) {
        EntryPointAccessors.fromApplication(context, CameraSessionEntryPoint::class.java)
            .cameraSession()
    }
    val request = session.surfaceRequest.collectAsStateWithLifecycle().value
    val ready = session.isPreviewReady.collectAsStateWithLifecycle().value
    val switching = session.isSwitchingCamera.collectAsStateWithLifecycle().value
    val front = session.isFrontCamera.collectAsStateWithLifecycle().value
    val hasAlternative = session.hasAlternativeCamera.collectAsStateWithLifecycle().value
    val failed = remember(session) { mutableStateOf(false) }
    val flash = remember(session) { mutableIntStateOf(0) }
    val pendingVideo = remember(session) { mutableStateOf<Boolean?>(null) }
    val galleryAfterStop = rememberSaveable { mutableStateOf(false) }
    val send = viewModel::processCommand

    val savedFrontCamera = rememberSaveable {
        mutableStateOf(false)
    }

    fun show(message: CameraMessage) = send(CameraCommand.ShowMessage(message))

    // Смена режима выполняется через setCameraMode без перезапуска этой корутины.
    LaunchedEffect(session) {
        try {
            session.bindCamera(
                lifecycleOwner = owner,
                mode = viewModel.state.value.cameraMode,
                preferFrontCamera = savedFrontCamera.value
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CameraScreen", "Ошибка подключения камеры", e)
            failed.value = true
        }
    }

    // Не оставляем экран в состоянии вечной загрузки, если камера не прислала кадр.
    LaunchedEffect(session, ready, switching, state.isVideoOperation) {
        if (!ready && !switching && !state.isVideoOperation) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(10_000L.milliseconds)
                if (!session.isPreviewReady.value) {
                    pendingVideo.value = null
                    failed.value = true
                }
            }
        }
    }

    ObserveCameraRotation(session, state.isVideoOperation)

    val requestVideo = rememberVideoRequest(
        onSettingsError = { show(CameraMessage.UNKNOWN_ERROR) },
        onStart = { withAudio -> pendingVideo.value = withAudio }
    )

    // Диалог разрешения может временно приостановить превью.
    LaunchedEffect(session, pendingVideo.value, ready, switching) {
        val audio = pendingVideo.value ?: return@LaunchedEffect
        if (!ready || switching || failed.value) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val current = viewModel.state.value
            if (pendingVideo.value != null && current.canChangeMode && current.cameraMode == CameraMode.VIDEO) {
                pendingVideo.value = null
                session.recordVideo(audio, send)
            }
        }
    }

    // При явном переходе в галерею ждём Finalize, чтобы файл появился в MediaStore.
    LaunchedEffect(galleryAfterStop.value, state.isVideoOperation) {
        if (galleryAfterStop.value && !state.isVideoOperation) {
            galleryAfterStop.value = false
            if (state.lastRecordingSaved) onOpenGallery()
        }
    }

    BackHandler(enabled = state.isVideoOperation || state.isTakingPhoto || switching) {
        if (state.isRecording || state.isStartingRecording) session.stopRecording()
    }

    CameraContent(
        state = state,
        request = request,
        ready = ready,
        switching = switching,
        front = front,
        hasAlternative = hasAlternative,
        failed = failed.value,
        flash = flash.intValue,
        onStreamChanged = session::onPreviewStreamStateChanged,
        zoomState = session.zoomState,
        onZoom = session::setZoomRatio,
        onModeSelected = { mode ->
            if (viewModel.state.value.canChangeMode && !session.isSwitchingCamera.value) {
                pendingVideo.value = null
                if (session.setCameraMode(mode)) {
                    send(CameraCommand.ChangeMode(mode))
                } else {
                    show(CameraMessage.CAMERA_INITIALIZATION_ERROR)
                }
            }
        },
        onCapture = {
            val current = viewModel.state.value
            when {
                session.isSwitchingCamera.value -> Unit
                current.isRecording -> session.stopRecording()
                !current.canChangeMode || !session.isPreviewReady.value -> Unit
                current.cameraMode == CameraMode.PHOTO -> scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    flash.intValue++
                    session.capturePhoto(send)
                }
                pendingVideo.value == null -> requestVideo()
            }
        },
        onSwitch = {
            if (viewModel.state.value.canSwitchCamera && pendingVideo.value == null) {
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    val result = try {
                        session.switchCamera(viewModel.state.value.cameraMode)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("CameraScreen", "Ошибка смены камеры", e)
                        session.stopRecording()
                        CameraSwitchResult.FAILED
                    }
                    when (result) {
                        CameraSwitchResult.SUCCESS -> {
                            savedFrontCamera.value = session.isFrontCamera.value
                        }
                        CameraSwitchResult.BUSY -> Unit
                        CameraSwitchResult.CAMERA_UNAVAILABLE -> show(CameraMessage.CAMERA_UNAVAILABLE)
                        CameraSwitchResult.PREVIOUS_CAMERA_RESTORED -> show(
                            if (viewModel.state.value.isRecording) CameraMessage.CAMERA_SWITCH_RECORDING_ERROR
                            else CameraMessage.CAMERA_SWITCH_ERROR
                        )
                        CameraSwitchResult.FAILED -> {
                            failed.value = true
                            show(CameraMessage.CAMERA_SWITCH_ERROR)
                        }
                    }
                }
            }
        },
        onGallery = {
            val current = viewModel.state.value
            if (!session.isSwitchingCamera.value) {
                if (current.isRecording) {
                    galleryAfterStop.value = true
                    session.stopRecording()
                } else if (current.canChangeMode) {
                    onOpenGallery()
                }
            }
        },
        onRetry = { retry.intValue++ }
    )
}
