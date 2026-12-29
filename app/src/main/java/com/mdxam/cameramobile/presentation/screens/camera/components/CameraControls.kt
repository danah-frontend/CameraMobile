package com.mdxam.cameramobile.presentation.screens.camera.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as DrawSize
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mdxam.cameramobile.R
import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.presentation.components.rememberGalleryThumbnail
import com.mdxam.cameramobile.presentation.screens.camera.CameraMode
import com.mdxam.cameramobile.presentation.screens.camera.CameraScreenState
import com.mdxam.cameramobile.presentation.ui.theme.RecordingRed
import com.mdxam.cameramobile.presentation.ui.theme.ShutterWhite

@Composable
internal fun CameraModeSelector(
    mode: CameraMode,
    enabled: Boolean,
    onSelect: (CameraMode) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.selectableGroup()
            .background(colors.surfaceContainer, CircleShape)
            .padding(4.dp)
    ) {
        CameraMode.entries.forEach { item ->
            val selected = item == mode
            val label = if (item == CameraMode.PHOTO) R.string.camera_mode_photo else R.string.camera_mode_video
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) colors.primary else colors.surfaceContainer)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.Tab,
                        onClick = { if (!selected) onSelect(item) }
                    )
                    .sizeIn(minWidth = 88.dp, minHeight = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(label),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) colors.onPrimary else colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun CameraControls(
    state: CameraScreenState,
    vertical: Boolean,
    ready: Boolean,
    switching: Boolean,
    hasAlternative: Boolean,
    onCapture: () -> Unit,
    onSwitch: () -> Unit,
    onGallery: () -> Unit
) {
    val canInteract = state.canSwitchCamera && !switching
    val gallery = @Composable {
        GalleryButton(state.latestMediaFile, canInteract, onGallery)
    }
    val shutter = @Composable {
        ShutterButton(state, canInteract && (ready || state.isRecording), onCapture)
    }
    val switch = @Composable {
        SwitchCameraButton(ready && canInteract && hasAlternative, onSwitch)
    }
    if (vertical) {
        Column(
            Modifier.fillMaxHeight().width(94.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            // Каждой кнопке оставляем место даже в низком альбомном окне.
            Box(Modifier.weight(1.1f), contentAlignment = Alignment.Center) { switch() }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { shutter() }
            Box(Modifier.weight(1.1f), contentAlignment = Alignment.Center) { gallery() }
        }
    } else {
        Row(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().height(100.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            gallery()
            shutter()
            switch()
        }
    }
}

@Composable
private fun ShutterButton(state: CameraScreenState, enabled: Boolean, onClick: () -> Unit) {
    val photo = state.cameraMode == CameraMode.PHOTO
    val description = stringResource(
        when {
            state.isFinalizing -> R.string.recording_finishing
            state.isTakingPhoto -> R.string.camera_photo_saving
            state.isStartingRecording -> R.string.common_wait
            state.isRecording -> R.string.cd_stop_recording
            photo -> R.string.cd_take_photo
            else -> R.string.cd_start_recording
        }
    )
    val innerSize = animateDpAsState(if (state.isRecording) 30.dp else 58.dp)
    val color = if (photo) ShutterWhite else RecordingRed
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(78.dp)
            .border(3.dp, ShutterWhite.copy(alpha = if (enabled) 1f else 0.45f), CircleShape)
            .semantics { contentDescription = description }
    ) {
        if (state.isFinalizing || state.isStartingRecording || state.isTakingPhoto) {
            CircularProgressIndicator(Modifier.size(36.dp), color = color)
        } else {
            Box(
                Modifier.size(innerSize.value)
                    .background(
                        color.copy(alpha = if (enabled) 1f else 0.45f),
                        if (state.isRecording) RoundedCornerShape(7.dp) else CircleShape
                    )
            )
        }
    }
}

@Composable
private fun SwitchCameraButton(enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.cd_switch_camera)
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f)
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(56.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
            .semantics { contentDescription = label }
    ) {
        Canvas(Modifier.size(28.dp)) {
            val stroke = 2.dp.toPx()
            val d = size.width
            repeat(2) { half ->
                rotate(180f * half) {
                    drawArc(color, 198f, 140f, false, Offset(d * .1f, d * .1f),
                        DrawSize(d * .8f, d * .8f), style = Stroke(stroke, cap = StrokeCap.Round))
                    val tip = Offset(.88f * d, .36f * d)
                    drawLine(color, tip, tip + Offset(0f, -.21f * d), stroke, StrokeCap.Round)
                    drawLine(color, tip, tip + Offset(-.21f * d, 0f), stroke, StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun GalleryButton(media: MediaFile?, enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.cd_open_gallery)
    val thumbnail = rememberGalleryThumbnail(media)
    val shape = RoundedCornerShape(16.dp)
    val color = MaterialTheme.colorScheme.onSurface
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(56.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .semantics { contentDescription = label }
    ) {
        if (thumbnail != null) {
            Image(
                thumbnail.asImageBitmap(), contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(shape), contentScale = ContentScale.Crop
            )
        } else {
            Canvas(Modifier.size(26.dp)) {
                val d = size.width
                val stroke = 2.dp.toPx()
                drawRoundRect(color, cornerRadius = CornerRadius(4.dp.toPx()), style = Stroke(stroke))
                drawCircle(color, d * .09f, Offset(d * .3f, d * .3f))
                drawLine(color, Offset(d * .12f, d * .84f), Offset(d * .53f, d * .46f), stroke)
                drawLine(color, Offset(d * .53f, d * .46f), Offset(d * .88f, d * .81f), stroke)
            }
        }
    }
}
