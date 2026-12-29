package com.mdxam.cameramobile.presentation.screens.camera.components

import androidx.camera.core.ZoomState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mdxam.cameramobile.R
import com.mdxam.cameramobile.presentation.screens.camera.CameraMode
import com.mdxam.cameramobile.presentation.screens.camera.CameraScreenState
import com.mdxam.cameramobile.presentation.screens.camera.formatRecordingDuration
import com.mdxam.cameramobile.presentation.ui.theme.CameraOverlay
import com.mdxam.cameramobile.presentation.ui.theme.RecordingContainer
import com.mdxam.cameramobile.presentation.ui.theme.RecordingRed
import kotlin.math.abs

@Composable
internal fun LandscapeCameraLayout(
    mode: CameraMode,
    modeEnabled: Boolean,
    onModeSelected: (CameraMode) -> Unit,
    viewfinder: @Composable (Modifier) -> Unit,
    controls: @Composable () -> Unit
) {
    val safe = WindowInsets.safeDrawing
    BoxWithConstraints(
        Modifier.fillMaxSize().windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal))
    ) {
        // Боковые панели делят свободное пространство поровну.
        // В узком окне уменьшаем кадр, сохраняя пропорции и место под кнопки.
        val rail = minOf(116.dp, maxWidth / 4)
        val frameWidth = minOf(maxHeight * (4f / 3f), maxWidth - rail * 2)
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val side = Modifier.weight(1f).fillMaxHeight()
                .windowInsetsPadding(safe.only(WindowInsetsSides.Vertical))
            Box(side, contentAlignment = Alignment.Center) {
                LandscapeModes(mode, modeEnabled, onModeSelected)
            }
            viewfinder(Modifier.width(frameWidth).aspectRatio(4f / 3f))
            Box(side, contentAlignment = Alignment.Center) { controls() }
        }
    }
}

@Composable
private fun LandscapeModes(mode: CameraMode, enabled: Boolean, onSelect: (CameraMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.selectableGroup().padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CameraMode.entries.forEach { item ->
            val selected = item == mode
            Box(
                modifier = Modifier.width(108.dp).heightIn(min = 52.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.primary else colors.surfaceContainer)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.Tab,
                        onClick = { if (!selected) onSelect(item) }
                    )
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(
                        if (item == CameraMode.PHOTO) R.string.camera_mode_photo else R.string.camera_mode_video
                    ),
                    color = if (selected) colors.onPrimary else colors.onSurface,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
internal fun LandscapeIndicators(
    state: CameraScreenState,
    front: Boolean,
    ready: Boolean,
    zoomState: LiveData<ZoomState>?,
    onZoom: (Float) -> Unit
) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 440.dp * LocalDensity.current.fontScale
        val top = maxOf(28.dp, safe.calculateTopPadding() + 4.dp)
        val bottom = maxOf(22.dp, safe.calculateBottomPadding() + 4.dp)
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 16.dp)
                .padding(top = top).heightIn(min = 48.dp)
        ) {
            if (ready) {
                CameraBadge(
                    text = stringResource(
                        if (front) R.string.camera_lens_front else R.string.camera_lens_back
                    ),
                    modifier = Modifier.align(Alignment.CenterStart),
                    iconOnly = compact && state.isRecording
                )
            }
            if (state.isRecording) {
                LandscapeTimer(state.recordingDuration, Modifier.align(Alignment.Center))
                CameraBadge(
                    text = stringResource(
                        if (state.isAudioEnabled) R.string.recording_with_audio else R.string.recording_without_audio
                    ),
                    modifier = Modifier.align(Alignment.CenterEnd),
                    iconOnly = compact,
                    microphone = state.isAudioEnabled
                )
            }
        }
        if (state.cameraMode == CameraMode.PHOTO && ready && !state.isTakingPhoto) {
            LandscapeZoom(
                zoomState, onZoom,
                Modifier.align(Alignment.BottomCenter).padding(bottom = bottom)
            )
        }
    }
}

@Composable
private fun LandscapeTimer(duration: Long, modifier: Modifier) {
    val time = formatRecordingDuration(duration)
    val label = stringResource(R.string.cd_recording_duration, time)
    Row(
        modifier.background(RecordingContainer, CircleShape)
            .semantics { contentDescription = label }
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(11.dp).background(RecordingRed, CircleShape))
        Text(time, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CameraBadge(
    text: String,
    modifier: Modifier,
    iconOnly: Boolean,
    microphone: Boolean? = null
) {
    val color = if (microphone == false) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier.background(CameraOverlay, CircleShape)
            .semantics { if (iconOnly) contentDescription = text }
            .padding(horizontal = 11.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(18.dp)) {
            val d = size.width
            val line = 1.5.dp.toPx()
            val stroke = Stroke(line, cap = StrokeCap.Round)
            if (microphone == null) {
                drawRoundRect(color, Offset(.06f * d, .25f * d), Size(.88f * d, .61f * d),
                    CornerRadius(.12f * d), style = stroke)
                drawCircle(color, .17f * d, Offset(.5f * d, .55f * d), style = stroke)
                drawLine(color, Offset(.38f * d, .13f * d), Offset(.62f * d, .13f * d), line, StrokeCap.Round)
            } else {
                drawRoundRect(color, Offset(.36f * d, .07f * d), Size(.28f * d, .50f * d),
                    CornerRadius(.14f * d), style = stroke)
                drawArc(color, 0f, 180f, false, Offset(.19f * d, .12f * d),
                    Size(.62f * d, .62f * d), style = stroke)
                drawLine(color, Offset(.5f * d, .74f * d), Offset(.5f * d, .94f * d), line, StrokeCap.Round)
                if (!microphone) {
                    drawLine(color, Offset(.1f * d, .1f * d), Offset(.90f * d, .90f * d), line, StrokeCap.Round)
                }
            }
        }
        if (!iconOnly) Text(text, fontSize = 14.sp, color = color, maxLines = 1)
    }
}

@Composable
private fun LandscapeZoom(
    source: LiveData<ZoomState>?,
    onZoom: (Float) -> Unit,
    modifier: Modifier
) {
    val owner = LocalLifecycleOwner.current
    val current = remember(source) { mutableStateOf(source?.value) }
    DisposableEffect(source, owner) {
        val observer = Observer<ZoomState> { current.value = it }
        source?.observe(owner, observer)
        onDispose { source?.removeObserver(observer) }
    }
    val zoom = current.value
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.selectableGroup().background(CameraOverlay, CircleShape).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (step in 1..2) {
            val ratio = step.toFloat()
            val enabled = zoom == null || ratio in zoom.minZoomRatio..zoom.maxZoomRatio
            val selected = abs((zoom?.zoomRatio ?: 1f) - ratio) < 0.01f
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(if (selected) colors.primary else androidx.compose.ui.graphics.Color.Transparent)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onZoom(ratio) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.camera_zoom, step.toString()),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        !enabled -> colors.onSurface.copy(alpha = 0.38f)
                        selected -> colors.onPrimary
                        else -> colors.onSurface
                    }
                )
            }
        }
    }
}
