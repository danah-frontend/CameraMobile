package com.mdxam.cameramobile.presentation.screens.camera.components

import android.hardware.display.DisplayManager
import android.view.Surface
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.SurfaceRequest
import androidx.camera.viewfinder.core.FocusState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mdxam.cameramobile.R
import com.mdxam.cameramobile.presentation.screens.camera.CameraSession
import com.mdxam.cameramobile.presentation.ui.theme.CameraOverlay
import com.mdxam.cameramobile.presentation.ui.theme.ShutterWhite
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun CameraPreview(
    request: SurfaceRequest,
    gesturesEnabled: Boolean,
    onStreamChanged: (SurfaceRequest, Int) -> Unit,
    modifier: Modifier = Modifier,
    zoomIndicatorInset: Dp = 16.dp
) {
    val focus = remember(request) { mutableStateOf<Pair<Offset, Int>?>(null) }
    val zoom = remember(request) { mutableFloatStateOf(0f) }

    Box(modifier) {
        CameraXViewfinder(
            surfaceRequest = request,
            modifier = Modifier.fillMaxSize(),
            onStreamStateChanged = { onStreamChanged(request, it) },
            isTapToFocusEnabled = gesturesEnabled,
            onTapToFocus = { point, status -> focus.value = point to status },
            isPinchToZoomEnabled = gesturesEnabled,
            onZoomRatioChanged = { zoom.floatValue = it }
        )

        focus.value?.let { (point, status) ->
            LaunchedEffect(point, status) {
                delay((if (status == FocusState.STARTED) 2500L else 850L).milliseconds)
                focus.value = null
            }
            val color = when (status) {
                FocusState.FAILED, FocusState.NOT_FOCUSED -> MaterialTheme.colorScheme.error
                FocusState.FOCUSED -> MaterialTheme.colorScheme.primary
                else -> ShutterWhite
            }
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(color, 30.dp.toPx(), point, style = Stroke(2.dp.toPx()))
            }
        }

        if (zoom.floatValue > 0f) {
            LaunchedEffect(zoom.floatValue) {
                delay(1200L.milliseconds)
                zoom.floatValue = 0f
            }
            Text(
                text = stringResource(
                    R.string.camera_zoom,
                    String.format(LocalConfiguration.current.locales[0], "%.1f", zoom.floatValue)
                ),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 16.sp,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = zoomIndicatorInset)
                    .background(CameraOverlay, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
internal fun PhotoFlash(trigger: Int) {
    val opacity = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            opacity.snapTo(0.82f)
            opacity.animateTo(0f, tween(220))
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(ShutterWhite, alpha = opacity.value)
    }
}

// DisplayListener учитывает и поворот на 180°, когда Activity не пересоздаётся.
@Composable
internal fun ObserveCameraRotation(session: CameraSession, recording: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, session, recording) {
        val manager = view.context.getSystemService(DisplayManager::class.java)
        fun update() {
            if (!recording) {
                session.updateTargetRotation(view.display?.rotation ?: Surface.ROTATION_0)
            }
        }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == view.display?.displayId) update()
            }
        }
        update()
        manager.registerDisplayListener(listener, null)
        onDispose { manager.unregisterDisplayListener(listener) }
    }
}
