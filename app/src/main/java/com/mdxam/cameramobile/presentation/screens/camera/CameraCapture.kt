package com.mdxam.cameramobile.presentation.screens.camera

import android.net.Uri
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.video.VideoRecordEvent
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

// Преобразуем результаты CameraX в команды экрана. ViewModel не хранит CameraSession.
internal suspend fun CameraSession.capturePhoto(send: (CameraCommand) -> Unit) {
    send(CameraCommand.PhotoCaptureStarted)
    try {
        val uri = takePhoto()
        if (uri == null || uri == Uri.EMPTY) {
            send(CameraCommand.PhotoFailed(CameraMessage.PHOTO_SAVE_ERROR))
        } else {
            send(CameraCommand.PhotoSaved)
        }
    } catch (e: CancellationException) {
        send(CameraCommand.PhotoCancelled)
        throw e
    } catch (e: Exception) {
        Log.e("CameraCapture", "Не удалось снять фото", e)
        val message = if (e is ImageCaptureException && e.imageCaptureError == ImageCapture.ERROR_FILE_IO) {
            CameraMessage.PHOTO_SAVE_ERROR
        } else {
            CameraMessage.PHOTO_CAPTURE_ERROR
        }
        send(CameraCommand.PhotoFailed(message))
    }
}

internal fun CameraSession.recordVideo(withAudio: Boolean, send: (CameraCommand) -> Unit) {
    send(CameraCommand.RecordingStarting)
    startRecording(
        withAudio = withAudio,
        onFinalizing = { send(CameraCommand.RecordingFinalizing) },
        onError = { send(CameraCommand.RecordingFailed(CameraMessage.RECORDING_START_ERROR)) },
        onEvent = { event, audioEnabled ->
            when (event) {
                is VideoRecordEvent.Start -> send(CameraCommand.RecordingStarted(audioEnabled))
                is VideoRecordEvent.Status -> {
                    val nanos = event.recordingStats.recordedDurationNanos
                    send(CameraCommand.UpdateRecordingDuration(TimeUnit.NANOSECONDS.toMillis(nanos)))
                }
                is VideoRecordEvent.Finalize -> {
                    val command = when {
                        event.error == VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE ->
                            CameraCommand.RecordingFailed(CameraMessage.INSUFFICIENT_STORAGE)
                        event.hasError() || event.outputResults.outputUri == Uri.EMPTY ->
                            CameraCommand.RecordingFailed(CameraMessage.RECORDING_SAVE_ERROR)
                        else -> CameraCommand.RecordingFinished(audioEnabled)
                    }
                    send(command)
                }
            }
        }
    )
}
