package com.mdxam.cameramobile.presentation.screens.camera

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.SessionConfig
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.takePicture
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.video.ExperimentalPersistentRecording
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

enum class CameraMode {
    PHOTO,
    VIDEO
}

enum class CameraSwitchResult {
    SUCCESS,
    BUSY,
    CAMERA_UNAVAILABLE,
    PREVIOUS_CAMERA_RESTORED,
    FAILED
}

class CameraSession(
    context: Context
) {

    private companion object {
        const val TAG = "CameraSession"
        const val CAMERA_SWITCH_TIMEOUT = 5000L
        const val DIRECTORY_NAME = "CameraMobile"
    }

    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    // Управление сессией камеры
    private var cameraProvider: ProcessCameraProvider? = null
    private var lifecycleOwner: LifecycleOwner? = null
    private var sessionConfig: SessionConfig? = null

    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

    // Состояние переключения камеры
    private val _isSwitchingCamera = MutableStateFlow(false)

    val isSwitchingCamera: StateFlow<Boolean> =
        _isSwitchingCamera.asStateFlow()

    private var switchJob: Job? = null

    // Предварительный просмотр
    private val _surfaceRequest = MutableStateFlow<SurfaceRequest?>(null)

    val surfaceRequest: StateFlow<SurfaceRequest?> =
        _surfaceRequest.asStateFlow()

    private val _isPreviewReady = MutableStateFlow(false)

    val isPreviewReady: StateFlow<Boolean> =
        _isPreviewReady.asStateFlow()

    // Фотосъёмка
    private val imageCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .build()

    private var takingPhoto = false

    // Настройка качества видеозаписи
    private val qualitySelector = QualitySelector.fromOrderedList(
        listOf(Quality.FHD, Quality.HD, Quality.SD),
        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
    )

    // Видеозапись
    private val recorder = Recorder.Builder()
        .setQualitySelector(qualitySelector)
        .build()

    private val videoCapture = VideoCapture.withOutput(recorder)

    private var recording: Recording? = null
    private var recordingStarted = false
    private var finalizing = false

    // Остановка записи при уходе приложения в фон
    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_STOP) {
            switchJob?.cancel()
            stopRecording()
        }
    }

    // Первоначальное подключение камеры
    suspend fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        mode: CameraMode
    ): Unit = withContext(Dispatchers.Main.immediate) {

        val provider = ProcessCameraProvider.awaitInstance(appContext)

        check(cameraProvider == null) {
            "Сессия камеры уже подключена"
        }

        cameraProvider = provider
        this@CameraSession.lifecycleOwner = lifecycleOwner

        try {
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            cameraSelector = when {
                provider.hasCamera(
                    CameraSelector.DEFAULT_BACK_CAMERA
                ) -> CameraSelector.DEFAULT_BACK_CAMERA

                provider.hasCamera(
                    CameraSelector.DEFAULT_FRONT_CAMERA
                ) -> CameraSelector.DEFAULT_FRONT_CAMERA

                else -> throw IllegalStateException(
                    "Нет доступных камер"
                )
            }

            bindUseCases(mode)

            awaitCancellation()

        } finally {
            release()
        }
    }

    // Переключение между основной и фронтальной камерой
    suspend fun switchCamera(
        mode: CameraMode
    ): CameraSwitchResult = withContext(Dispatchers.Main.immediate) {

        val provider = cameraProvider
            ?: return@withContext CameraSwitchResult.CAMERA_UNAVAILABLE

        val previousConfig = sessionConfig
            ?: return@withContext CameraSwitchResult.CAMERA_UNAVAILABLE

        if (
            _isSwitchingCamera.value ||
            finalizing ||
            takingPhoto ||
            !_isPreviewReady.value ||
            (recording != null && !recordingStarted)
        ) {
            return@withContext CameraSwitchResult.BUSY
        }

        val previousSelector = cameraSelector

        val newSelector = if (
            previousSelector == CameraSelector.DEFAULT_BACK_CAMERA
        ) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val previousMode = if (
            videoCapture in previousConfig.useCases
        ) {
            CameraMode.VIDEO
        } else {
            CameraMode.PHOTO
        }

        val targetMode = if (recording != null) {
            CameraMode.VIDEO
        } else {
            mode
        }

        _isSwitchingCamera.value = true

        val currentJob = currentCoroutineContext().job
        switchJob = currentJob

        try {
            // Проверка наличия другой камеры
            val available = try {
                provider.hasCamera(newSelector)
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка проверки камеры", e)
                false
            }

            if (!available) {
                return@withContext CameraSwitchResult.CAMERA_UNAVAILABLE
            }

            // Попытка подключения новой камеры
            if (bindAndAwaitPreview(targetMode, newSelector)) {
                Log.d(TAG, "Камера успешно переключена")

                return@withContext CameraSwitchResult.SUCCESS
            }

            Log.w(TAG, "Восстановление предыдущей камеры")

            // Проверяем, сохранилась ли старая конфигурация
            if (
                sessionConfig === previousConfig &&
                provider.isBound(previousConfig) &&
                _isPreviewReady.value
            ) {
                return@withContext CameraSwitchResult.PREVIOUS_CAMERA_RESTORED
            }

            // Попытка восстановления предыдущей камеры
            if (bindAndAwaitPreview(previousMode, previousSelector)) {
                Log.d(TAG, "Предыдущая камера восстановлена")

                return@withContext CameraSwitchResult.PREVIOUS_CAMERA_RESTORED
            }

            // Обе попытки завершились ошибкой
            Log.e(TAG, "Не удалось восстановить камеру")

            stopRecording()
            unbindCurrentConfig()

            CameraSwitchResult.FAILED

        } finally {
            if (switchJob === currentJob) {
                switchJob = null
                _isSwitchingCamera.value = false
            }
        }
    }

    // Подключение камеры с ожиданием изображения
    private suspend fun bindAndAwaitPreview(
        mode: CameraMode,
        selector: CameraSelector
    ): Boolean {

        return try {
            bindUseCases(mode, selector)

            val ready = withTimeoutOrNull(CAMERA_SWITCH_TIMEOUT.milliseconds) {
                _isPreviewReady.first { it }
            }

            if (ready != true) {
                Log.e(TAG, "Превышено время ожидания изображения")
                false
            } else {
                true
            }

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка подключения камеры", e)
            false
        }
    }

    // Обновление состояния потока предварительного просмотра
    fun onPreviewStreamStateChanged(
        request: SurfaceRequest,
        state: Int
    ) {
        if (request !== _surfaceRequest.value) return

        _isPreviewReady.value =
            state == Preview.STREAM_STATE_STREAMING
    }

    // Переключение режима съёмки
    fun setCameraMode(mode: CameraMode): Boolean {

        if (cameraProvider == null || lifecycleOwner == null) {
            return false
        }

        if (
            recording != null ||
            finalizing ||
            takingPhoto ||
            _isSwitchingCamera.value
        ) {
            return false
        }

        val currentConfig = sessionConfig ?: return false

        val alreadySelected = when (mode) {
            CameraMode.PHOTO -> imageCapture in currentConfig.useCases
            CameraMode.VIDEO -> videoCapture in currentConfig.useCases
        }

        if (alreadySelected) return true

        return try {
            bindUseCases(mode)
            true

        } catch (e: Exception) {
            Log.e(TAG, "Ошибка переключения режима", e)
            false
        }
    }

    // Настройка ориентации создаваемых медиафайлов
    fun updateTargetRotation(rotation: Int) {
        imageCapture.targetRotation = rotation

        if (recording == null && !finalizing) {
            videoCapture.targetRotation = rotation
        }
    }

    // Создание фотографии
    suspend fun takePhoto(): Uri? =
        withContext(Dispatchers.Main.immediate) {

            check(
                !takingPhoto &&
                        !_isSwitchingCamera.value &&
                        recording == null &&
                        !finalizing
            ) {
                "Камера занята"
            }

            check(
                _isPreviewReady.value &&
                        sessionConfig?.useCases?.contains(imageCapture) == true
            ) {
                "Камера не готова к фотосъёмке"
            }

            takingPhoto = true

            try {
                val result = imageCapture.takePicture(
                    createPhotoOutputOptions()
                )

                result.savedUri

            } finally {
                takingPhoto = false
            }
        }

    // Настройка сохранения фотографии
    private fun createPhotoOutputOptions(): ImageCapture.OutputFileOptions {

        val values = ContentValues().apply {

            put(
                MediaStore.Images.Media.DISPLAY_NAME,
                "photo_${System.currentTimeMillis()}.jpg"
            )

            put(
                MediaStore.Images.Media.MIME_TYPE,
                "image/jpeg"
            )

            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/$DIRECTORY_NAME"
            )
        }

        return ImageCapture.OutputFileOptions.Builder(
            appContext.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ).build()
    }

    // Начало видеозаписи
    @androidx.annotation.OptIn(ExperimentalPersistentRecording::class)
    fun startRecording(
        withAudio: Boolean,
        onEvent: (VideoRecordEvent, Boolean) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (
            recording != null ||
            finalizing ||
            takingPhoto ||
            _isSwitchingCamera.value
        ) {
            return
        }

        if (
            !_isPreviewReady.value ||
            sessionConfig?.useCases?.contains(videoCapture) != true
        ) {
            onError(
                IllegalStateException(
                    "Камера не готова к видеозаписи"
                )
            )
            return
        }

        try {
            var pendingRecording = recorder.prepareRecording(
                appContext,
                createVideoOutputOptions()
            ).asPersistentRecording()

            val hasAudioPermission = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            val audioEnabled = withAudio && hasAudioPermission

            if (audioEnabled) {
                pendingRecording = pendingRecording.withAudioEnabled()
            }

            recordingStarted = false

            recording = pendingRecording.start(
                mainExecutor
            ) { event ->

                handleVideoRecordEvent(event)

                onEvent(event, audioEnabled)
            }

        } catch (e: Exception) {
            recordingStarted = false

            Log.e(TAG, "Ошибка запуска видеозаписи", e)

            onError(e)
        }
    }

    // Остановка видеозаписи
    fun stopRecording() {
        val activeRecording = recording ?: return

        if (finalizing) return

        finalizing = true

        activeRecording.stop()
    }

    // Настройка сохранения видеозаписи
    private fun createVideoOutputOptions(): MediaStoreOutputOptions {

        val values = ContentValues().apply {

            put(
                MediaStore.Video.Media.DISPLAY_NAME,
                "video_${System.currentTimeMillis()}.mp4"
            )

            put(
                MediaStore.Video.Media.MIME_TYPE,
                "video/mp4"
            )

            put(
                MediaStore.Video.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MOVIES}/$DIRECTORY_NAME"
            )
        }

        return MediaStoreOutputOptions.Builder(
            appContext.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )
            .setContentValues(values)
            .build()
    }

    // Обработка событий видеозаписи
    private fun handleVideoRecordEvent(event: VideoRecordEvent) {
        when (event) {

            is VideoRecordEvent.Start -> {
                recordingStarted = true

                Log.d(TAG, "Видеозапись началась")
            }

            is VideoRecordEvent.Status -> {
                // Статистика передаётся через onEvent
            }

            is VideoRecordEvent.Finalize -> {
                recording?.close()

                recording = null
                recordingStarted = false
                finalizing = false

                if (event.hasError()) {
                    Log.e(
                        TAG,
                        "Ошибка видеозаписи: ${event.error}",
                        event.cause
                    )
                } else {
                    Log.d(
                        TAG,
                        "Видео сохранено: ${event.outputResults.outputUri}"
                    )
                }
            }
        }
    }

    // Привязка конфигурации камеры к жизненному циклу
    private fun bindUseCases(
        mode: CameraMode,
        selector: CameraSelector = cameraSelector
    ) {
        val provider = checkNotNull(cameraProvider)
        val owner = checkNotNull(lifecycleOwner)

        val preview = Preview.Builder().build()

        val config = when (mode) {
            CameraMode.PHOTO -> SessionConfig(
                preview,
                imageCapture
            )

            CameraMode.VIDEO -> SessionConfig(
                preview,
                videoCapture
            )
        }

        preview.setSurfaceProvider(mainExecutor) { request ->
            if (sessionConfig === config) {
                _isPreviewReady.value = false
                _surfaceRequest.value = request
            } else {
                request.willNotProvideSurface()
            }
        }

        provider.bindToLifecycle(
            owner,
            selector,
            config
        )

        cameraSelector = selector
        sessionConfig = config

        _isPreviewReady.value = false
        _surfaceRequest.value = null
    }

    // Отвязка текущей конфигурации камеры
    private fun unbindCurrentConfig() {
        val config = sessionConfig

        sessionConfig = null

        _surfaceRequest.value = null
        _isPreviewReady.value = false

        if (config != null) {
            try {
                cameraProvider?.unbind(config)
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка освобождения камеры", e)
            }
        }
    }

    // Освобождение ресурсов камеры
    private fun release() {
        switchJob?.cancel()
        switchJob = null

        _isSwitchingCamera.value = false

        lifecycleOwner?.lifecycle?.removeObserver(lifecycleObserver)

        stopRecording()

        unbindCurrentConfig()

        cameraProvider = null
        lifecycleOwner = null
    }
}