package com.mdxam.cameramobile.presentation.screens.camera

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mdxam.cameramobile.R
import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.usecase.GetLatestMediaFileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retry
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val getLatestMediaFileUseCase: GetLatestMediaFileUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(CameraScreenState())

    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // До Finalize оставляем предыдущий файл. После завершения записи
            // заново читаем MediaStore, даже если уведомление уже пришло.
            state.map { it.isVideoOperation }
                .distinctUntilChanged()
                .collectLatest { recording ->
                    if (!recording) observeLatestMedia()
                }
        }
    }

    private suspend fun observeLatestMedia() {
        getLatestMediaFileUseCase()
            .retry(2) { error ->
                if (error is IOException) {
                    delay(1000L.milliseconds)
                    true
                } else {
                    false
                }
            }
            .catch { error ->
                Log.e(
                    "CameraViewModel",
                    "Ошибка получения последнего медиафайла",
                    error
                )

                processCommand(
                    CameraCommand.ShowMessage(
                        CameraMessage.GALLERY_LOADING_ERROR
                    )
                )
            }
            .collect { mediaFile ->
                _state.update { it.copy(latestMediaFile = mediaFile) }
            }
    }

    fun processCommand(cameraCommand: CameraCommand) {
        _state.update { previousState ->

            val captureState = previousState.captureState

            when (cameraCommand) {

                // Изменение режима камеры
                is CameraCommand.ChangeMode -> {
                    if (
                        previousState.canChangeMode &&
                        previousState.cameraMode != cameraCommand.mode
                    ) {
                        previousState.copy(
                            cameraMode = cameraCommand.mode
                        )
                    } else {
                        previousState
                    }
                }

                // Начало фотографирования
                CameraCommand.PhotoCaptureStarted -> {
                    if (
                        captureState is CaptureState.Idle &&
                        previousState.cameraMode == CameraMode.PHOTO
                    ) {
                        previousState.copy(
                            captureState = CaptureState.TakingPhoto
                        )
                    } else {
                        previousState
                    }
                }

                CameraCommand.PhotoCancelled -> {
                    if (previousState.isTakingPhoto) {
                        previousState.copy(captureState = CaptureState.Idle)
                    } else {
                        previousState
                    }
                }

                // Успешное сохранение фотографии
                CameraCommand.PhotoSaved -> {
                    if (captureState is CaptureState.TakingPhoto) {
                        previousState.copy(
                            captureState = CaptureState.Idle
                        ).addMessage(CameraMessage.PHOTO_SAVED)
                    } else {
                        previousState
                    }
                }

                // Ошибка фотографирования
                is CameraCommand.PhotoFailed -> {
                    if (captureState is CaptureState.TakingPhoto) {
                        previousState.copy(
                            captureState = CaptureState.Idle
                        ).addMessage(cameraCommand.message)
                    } else {
                        previousState
                    }
                }

                // Подготовка видеозаписи
                CameraCommand.RecordingStarting -> {
                    if (
                        captureState is CaptureState.Idle &&
                        previousState.cameraMode == CameraMode.VIDEO
                    ) {
                        previousState.copy(
                            captureState = CaptureState.StartingRecording,
                            lastRecordingSaved = false
                        )
                    } else {
                        previousState
                    }
                }

                // Подтверждение начала видеозаписи
                is CameraCommand.RecordingStarted -> {
                    if (captureState is CaptureState.StartingRecording) {
                        previousState.copy(
                            captureState = CaptureState.Recording(
                                withAudio = cameraCommand.withAudio
                            )
                        )
                    } else {
                        previousState
                    }
                }

                // Обновление продолжительности видеозаписи
                is CameraCommand.UpdateRecordingDuration -> {
                    if (
                        captureState is CaptureState.Recording &&
                        cameraCommand.duration >= captureState.duration
                    ) {
                        previousState.copy(
                            captureState = captureState.copy(
                                duration = cameraCommand.duration
                            )
                        )
                    } else {
                        previousState
                    }
                }

                // Начало завершения видеозаписи
                CameraCommand.RecordingFinalizing -> {
                    if (
                        captureState is CaptureState.Recording ||
                        captureState is CaptureState.StartingRecording
                    ) {
                        previousState.copy(
                            captureState = CaptureState.Finalizing
                        )
                    } else {
                        previousState
                    }
                }

                // Успешное завершение видеозаписи
                is CameraCommand.RecordingFinished -> {
                    if (previousState.isVideoOperation) {

                        val message = if (cameraCommand.withAudio) {
                            CameraMessage.VIDEO_SAVED
                        } else {
                            CameraMessage.VIDEO_SAVED_WITHOUT_AUDIO
                        }

                        previousState.copy(
                            captureState = CaptureState.Idle,
                            lastRecordingSaved = true
                        ).addMessage(message)

                    } else {
                        previousState
                    }
                }

                // Ошибка видеозаписи
                is CameraCommand.RecordingFailed -> {
                    if (previousState.isVideoOperation) {
                        previousState.copy(
                            captureState = CaptureState.Idle
                        ).addMessage(cameraCommand.message)
                    } else {
                        previousState
                    }
                }

                // Добавление уведомления
                is CameraCommand.ShowMessage -> {
                    previousState.addMessage(cameraCommand.message)
                }

                // Удаление показанного уведомления
                is CameraCommand.MessageShown -> {
                    if (
                        previousState.messages.firstOrNull()?.id ==
                        cameraCommand.id
                    ) {
                        previousState.copy(
                            messages = previousState.messages.drop(1)
                        )
                    } else {
                        previousState
                    }
                }
            }
        }
    }
}

// Команды экрана камеры
sealed interface CameraCommand {

    data class ChangeMode(
        val mode: CameraMode
    ) : CameraCommand

    data object PhotoCaptureStarted : CameraCommand

    data object PhotoSaved : CameraCommand

    data object PhotoCancelled : CameraCommand

    data class PhotoFailed(
        val message: CameraMessage
    ) : CameraCommand

    data object RecordingStarting : CameraCommand

    data class RecordingStarted(
        val withAudio: Boolean
    ) : CameraCommand

    data class UpdateRecordingDuration(
        val duration: Long
    ) : CameraCommand

    data object RecordingFinalizing : CameraCommand

    data class RecordingFinished(
        val withAudio: Boolean
    ) : CameraCommand

    data class RecordingFailed(
        val message: CameraMessage
    ) : CameraCommand

    data class ShowMessage(
        val message: CameraMessage
    ) : CameraCommand

    data class MessageShown(
        val id: Long
    ) : CameraCommand
}

// Состояние экрана камеры
data class CameraScreenState(
    val cameraMode: CameraMode = CameraMode.PHOTO,
    val latestMediaFile: MediaFile? = null,
    val captureState: CaptureState = CaptureState.Idle,
    val lastRecordingSaved: Boolean = false,
    val messages: List<PendingCameraMessage> = emptyList(),
    private val nextMessageId: Long = 0L
) {

    val isRecording: Boolean
        get() = captureState is CaptureState.Recording

    val isTakingPhoto: Boolean
        get() = captureState is CaptureState.TakingPhoto

    val isFinalizing: Boolean
        get() = captureState is CaptureState.Finalizing

    val isStartingRecording: Boolean
        get() = captureState is CaptureState.StartingRecording

    val isVideoOperation: Boolean
        get() = isRecording || isStartingRecording || isFinalizing

    val canChangeMode: Boolean
        get() = captureState is CaptureState.Idle

    val canSwitchCamera: Boolean
        get() = captureState is CaptureState.Idle || isRecording

    val recordingDuration: Long
        get() = (captureState as? CaptureState.Recording)
            ?.duration ?: 0L

    val isAudioEnabled: Boolean
        get() = (captureState as? CaptureState.Recording)
            ?.withAudio ?: false

    fun addMessage(message: CameraMessage): CameraScreenState {
        return copy(
            messages = messages + PendingCameraMessage(
                id = nextMessageId,
                message = message
            ),
            nextMessageId = nextMessageId + 1
        )
    }
}

// Состояния процесса съёмки
sealed interface CaptureState {

    data object Idle : CaptureState

    data object TakingPhoto : CaptureState

    data object StartingRecording : CaptureState

    data class Recording(
        val duration: Long = 0L,
        val withAudio: Boolean
    ) : CaptureState

    data object Finalizing : CaptureState
}

// Уведомление, ожидающее отображения
data class PendingCameraMessage(
    val id: Long,
    val message: CameraMessage
)

// Сообщения и ошибки камеры
enum class CameraMessage(
    @StringRes val textRes: Int
) {

    PHOTO_SAVED(
        R.string.camera_photo_saved
    ),

    VIDEO_SAVED(
        R.string.recording_saved
    ),

    VIDEO_SAVED_WITHOUT_AUDIO(
        R.string.recording_saved_without_audio
    ),

    CAMERA_INITIALIZATION_ERROR(
        R.string.error_camera_initialization
    ),

    CAMERA_UNAVAILABLE(
        R.string.error_camera_unavailable
    ),

    CAMERA_SWITCH_ERROR(
        R.string.error_camera_switch
    ),

    CAMERA_SWITCH_RECORDING_ERROR(
        R.string.error_camera_switch_recording
    ),

    PHOTO_CAPTURE_ERROR(
        R.string.error_photo_capture
    ),

    PHOTO_SAVE_ERROR(
        R.string.error_photo_save
    ),

    RECORDING_START_ERROR(
        R.string.error_recording_start
    ),

    RECORDING_SAVE_ERROR(
        R.string.error_recording_save
    ),

    INSUFFICIENT_STORAGE(
        R.string.error_insufficient_storage
    ),

    GALLERY_LOADING_ERROR(
        R.string.error_gallery_loading
    ),

    UNKNOWN_ERROR(
        R.string.error_unknown
    )
}