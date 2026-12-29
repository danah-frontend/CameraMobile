package com.mdxam.cameramobile.presentation.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.net.toUri
import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.entity.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

private const val THUMBNAIL_SIZE = 180
private val thumbnailDispatcher = Dispatchers.IO.limitedParallelism(4)

@Composable
internal fun rememberGalleryThumbnail(media: MediaFile?, sizePx: Int = THUMBNAIL_SIZE): Bitmap? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current.applicationContext
    return produceState<Bitmap?>(null, media, sizePx) {
        // Пока загружается новый кадр, кнопка показывает предыдущую миниатюру.
        value = if (media == null) null else withContext(thumbnailDispatcher) {
            loadThumbnail(media.type == MediaType.VIDEO) {
                ensureActive()
                val uri = media.uri.toUri()
                try {
                    context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (media.type != MediaType.VIDEO) throw e
                    ensureActive()
                    videoFrame(context, uri, sizePx)
                }
            }
        }
    }.value
}

// На некоторых устройствах MediaStore публикует URI раньше, чем готова миниатюра.
internal suspend fun loadThumbnail(isVideo: Boolean, read: () -> Bitmap?): Bitmap? {
    val attempts = if (isVideo) 4 else 1
    repeat(attempts) { attempt ->
        if (attempt > 0) delay((200L * attempt).milliseconds)
        try {
            read()?.let { return it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (attempt == attempts - 1) {
                Log.w("GalleryThumbnail", "Не удалось загрузить миниатюру", e)
            }
        }
    }
    return null
}

private fun videoFrame(context: Context, uri: Uri, sizePx: Int): Bitmap? {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        return retriever.getScaledFrameAtTime(
            0L,
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            sizePx,
            sizePx
        )
    } finally {
        retriever.release()
    }
}
