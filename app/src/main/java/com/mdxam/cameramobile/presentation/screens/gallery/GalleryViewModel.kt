package com.mdxam.cameramobile.presentation.screens.gallery

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.usecase.GetAllMediaFilesUseCase
import com.mdxam.cameramobile.domain.usecase.GetMediaFileByUriUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject


@HiltViewModel
class GalleryViewModel @Inject constructor(
    private val getAllMediaFilesUseCase: GetAllMediaFilesUseCase,
    private val getMediaFileByUriUseCase: GetMediaFileByUriUseCase
) : ViewModel() {

    private val _state = MutableStateFlow<GalleryScreenState>(GalleryScreenState.Loading)
    val state = _state.asStateFlow()
    private var observation: Job? = null

    init {
        loadMediaFiles()
    }

    fun processCommand(command: GalleryCommand) {
        when (command) {
            GalleryCommand.Retry -> {
                if (_state.value is GalleryScreenState.Error) {
                    loadMediaFiles()
                }
            }
        }
    }

    // Между показом миниатюры и нажатием файл могли удалить вне приложения.
    internal suspend fun checkMedia(uri: String): MediaAvailability {
        return try {
            if (getMediaFileByUriUseCase(uri) != null) {
                MediaAvailability.AVAILABLE
            } else {
                loadMediaFiles()
                MediaAvailability.MISSING
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка проверки файла галереи", e)
            MediaAvailability.ERROR
        }
    }

    private fun loadMediaFiles() {
        observation?.cancel()
        _state.value = GalleryScreenState.Loading
        observation = getAllMediaFilesUseCase()
            .onEach { mediaFiles ->
                val newState = if (mediaFiles.isEmpty()) {
                    GalleryScreenState.Empty
                } else {
                    GalleryScreenState.Content(
                        groupMediaFilesByDate(mediaFiles)
                    )
                }

                _state.value = newState
            }
            .catch { exception ->
                Log.e(TAG, "Ошибка загрузки галереи", exception)

                _state.value = GalleryScreenState.Error
            }
            .launchIn(viewModelScope)
    }

    private suspend fun groupMediaFilesByDate(
        mediaFiles: List<MediaFile>
    ): Map<LocalDate, List<MediaFile>> = withContext(Dispatchers.Default) {

        val zoneId = ZoneId.systemDefault()

        mediaFiles.groupBy {
            Instant.ofEpochMilli(it.createdAt)
                .atZone(zoneId)
                .toLocalDate()
        }
    }


    private companion object {
        const val TAG = "GalleryViewModel"
    }

}

internal enum class MediaAvailability { AVAILABLE, MISSING, ERROR }

sealed interface GalleryCommand {
    data object Retry : GalleryCommand
}


sealed interface GalleryScreenState {

    data object Loading : GalleryScreenState

    data class Content(
        val mediaFilesByDate: Map<LocalDate, List<MediaFile>>
    ) : GalleryScreenState

    data object Empty : GalleryScreenState

    data object Error : GalleryScreenState
}
