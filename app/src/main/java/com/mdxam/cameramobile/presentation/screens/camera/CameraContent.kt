package com.mdxam.cameramobile.presentation.screens.camera

import androidx.camera.core.SurfaceRequest
import androidx.camera.core.ZoomState
import androidx.lifecycle.LiveData
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mdxam.cameramobile.R
import com.mdxam.cameramobile.presentation.screens.camera.components.CameraControls
import com.mdxam.cameramobile.presentation.screens.camera.components.CameraModeSelector
import com.mdxam.cameramobile.presentation.screens.camera.components.CameraPreview
import com.mdxam.cameramobile.presentation.screens.camera.components.LandscapeCameraLayout
import com.mdxam.cameramobile.presentation.screens.camera.components.LandscapeIndicators
import com.mdxam.cameramobile.presentation.screens.camera.components.PhotoFlash
import com.mdxam.cameramobile.presentation.ui.theme.CameraMobileTheme
import com.mdxam.cameramobile.presentation.ui.theme.CameraOverlay
import com.mdxam.cameramobile.presentation.ui.theme.RecordingContainer
import com.mdxam.cameramobile.presentation.ui.theme.RecordingRed
import java.util.Locale

@Composable
internal fun CameraContent(
    state: CameraScreenState,
    request: SurfaceRequest?,
    ready: Boolean,
    switching: Boolean,
    front: Boolean,
    hasAlternative: Boolean,
    failed: Boolean,
    flash: Int,
    onStreamChanged: (SurfaceRequest, Int) -> Unit,
    onModeSelected: (CameraMode) -> Unit,
    onCapture: () -> Unit,
    onSwitch: () -> Unit,
    onGallery: () -> Unit,
    onRetry: () -> Unit,
    zoomState: LiveData<ZoomState>? = null,
    onZoom: (Float) -> Unit = {}
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
        val landscape = maxWidth > maxHeight
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        val compact = maxHeight - insets.calculateTopPadding() - insets.calculateBottomPadding() < 320.dp
        val canShoot = ready && !failed && !switching
        val controls = @Composable {
            CameraControls(
                state, landscape, ready && !failed, switching, hasAlternative,
                onCapture, onSwitch, onGallery
            )
        }
        val viewfinder = @Composable { modifier: Modifier ->
            Box(
                modifier.clip(if (landscape) RectangleShape else RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                if (request != null && !failed) {
                    CameraPreview(
                        request = request,
                        gesturesEnabled = canShoot && state.canSwitchCamera,
                        onStreamChanged = onStreamChanged,
                        modifier = Modifier.fillMaxSize(),
                        zoomIndicatorInset = if (landscape && state.cameraMode == CameraMode.PHOTO) {
                            90.dp
                        } else {
                            16.dp
                        }
                    )
                }
                PhotoFlash(flash)
                if (landscape) {
                    LandscapeIndicators(
                        state = state,
                        front = front,
                        ready = canShoot,
                        zoomState = zoomState,
                        onZoom = onZoom
                    )
                } else if (ready && !switching && !failed && !compact) {
                    Text(
                        text = stringResource(
                            if (front) R.string.camera_lens_front else R.string.camera_lens_back
                        ),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                            .background(CameraOverlay, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                val status = when {
                    state.isFinalizing -> R.string.recording_finishing
                    state.isTakingPhoto -> R.string.camera_photo_saving
                    state.isStartingRecording -> R.string.common_wait
                    switching -> R.string.camera_switching
                    failed -> R.string.error_camera_initialization
                    !ready -> R.string.camera_initializing
                    else -> null
                }
                if (status != null) {
                    Column(
                        Modifier.background(CameraOverlay, RoundedCornerShape(20.dp)).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            stringResource(status),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        if (failed && !state.isVideoOperation) {
                            Button(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) {
                                Text(stringResource(R.string.common_retry), fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }

        if (landscape) {
            LandscapeCameraLayout(
                mode = state.cameraMode,
                modeEnabled = canShoot && state.canChangeMode,
                onModeSelected = onModeSelected,
                viewfinder = viewfinder,
                controls = controls
            )
            return@BoxWithConstraints
        }

        Column(
            Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.fillMaxWidth().padding(
                    vertical = if (compact) 0.dp else 8.dp,
                    horizontal = 8.dp
                ),
                contentAlignment = Alignment.Center
            ) {
                if (state.isRecording) {
                    RecordingIndicator(state.recordingDuration, state.isAudioEnabled)
                } else {
                    CameraModeSelector(state.cameraMode, canShoot && state.canChangeMode, onModeSelected)
                }
            }
            viewfinder(Modifier.weight(1f).widthIn(max = 780.dp).fillMaxWidth())
            controls()
        }
    }
}

internal fun formatRecordingDuration(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0L) / 1000
    return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}

@Composable
private fun RecordingIndicator(duration: Long, withAudio: Boolean) {
    val time = formatRecordingDuration(duration)
    val description = stringResource(R.string.cd_recording_duration, time)
    Row(
        Modifier.heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.background(RecordingContainer, CircleShape)
                .padding(horizontal = 14.dp, vertical = 9.dp)
                .semantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(10.dp).background(RecordingRed, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(time, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(
            text = stringResource(
                if (withAudio) R.string.recording_with_audio else R.string.recording_without_audio
            ),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (withAudio) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
        )
    }
}

