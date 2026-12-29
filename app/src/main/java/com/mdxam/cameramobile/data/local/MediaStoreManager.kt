package com.mdxam.cameramobile.data.local
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.core.database.getLongOrNull
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.io.IOException
import javax.inject.Inject
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MediaStoreManager @Inject constructor(
    @ApplicationContext private val context : Context
) {


    private val contentResolver = context.contentResolver

    private val collection =
        MediaStore.Files.getContentUri(
            MediaStore.VOLUME_EXTERNAL
        )

    //Какие столбцы мы получим при запросе к mediastore
    private val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Files.FileColumns.DURATION,
        MediaStore.Files.FileColumns.DATE_ADDED,
        MediaStore.Files.FileColumns.DATE_TAKEN
    )

    private val selection = """
    ${MediaStore.Files.FileColumns.OWNER_PACKAGE_NAME} = ?
    AND ${MediaStore.Files.FileColumns.IS_PENDING} = 0
    AND ${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)
""".trimIndent()

    private val selectionArgs = arrayOf(
        context.packageName,
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
    )


    private fun queryMediaFiles(
        uri : Uri = collection
    ) : List<MediaFileDto> {

        val filesList = mutableListOf<MediaFileDto>()

        contentResolver.query(
            uri,
            projection,
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val mediaTypeColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val durationColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DURATION)
            val dateAddedColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
            val dateTakenColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_TAKEN)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)

                val isVideo = cursor.getInt(mediaTypeColumn) ==
                        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO

                val duration = if (isVideo) {
                    cursor.getLongOrNull(durationColumn)
                } else {
                    null
                }

                val createdAt = cursor.getLongOrNull(dateTakenColumn)
                    ?.takeIf { it > 0 }
                    ?: (cursor.getLong(dateAddedColumn) * 1000L)

                val contentUri = ContentUris.withAppendedId(
                    collection,
                    id
                )

                filesList += MediaFileDto(
                    uri = contentUri.toString(),
                    isVideo = isVideo,
                    createdAt = createdAt,
                    duration = duration
                )
            }
        } ?: throw IOException("Не удалось получить медиафайлы")
        return filesList.sortedByDescending { it.createdAt }
    }

    fun getAllMediaFiles(): Flow<List<MediaFileDto>>{
        return observeMediaChanges()
            .conflate()
            .map { queryMediaFiles() }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)
    }

    suspend fun getMediaFileByUri(uri: String): MediaFileDto? =
        withContext(Dispatchers.IO) {

            val contentUri = uri.toUri()

            val id = contentUri.lastPathSegment?.toLongOrNull()
                ?: return@withContext null

            if (contentUri != ContentUris.withAppendedId(collection, id)) {
                return@withContext null
            }

            queryMediaFiles(contentUri).firstOrNull()
        }

    suspend fun deleteMediaFile(uri: String): Boolean =
        withContext(Dispatchers.IO) {
            val contentUri = uri.toUri()

            val id = contentUri.lastPathSegment?.toLongOrNull()
                ?: return@withContext false

            if (contentUri != ContentUris.withAppendedId(collection, id)) {
                return@withContext false
            }

            contentResolver.delete(
                contentUri,
                selection,
                selectionArgs
            ) > 0
        }

    // У незавершённой записи URI из коллекции Video, и она ещё может быть IS_PENDING.
    internal fun deleteBrokenVideo(uri: Uri) {
        val id = uri.lastPathSegment?.toLongOrNull() ?: return
        val primary = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        if (uri != ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id) &&
            uri != ContentUris.withAppendedId(primary, id)
        ) return

        // Finalize может прийти уже после закрытия экрана камеры.
        Dispatchers.IO.asExecutor().execute {
            try {
                contentResolver.delete(
                    uri,
                    "${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?",
                    arrayOf(context.packageName)
                )
            } catch (e: Exception) {
                Log.w("MediaStoreManager", "Не удалось удалить повреждённую запись", e)
            }
        }
    }

    private fun observeMediaChanges(): Flow<Unit> =
        callbackFlow {
            val observer = object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) {
                    trySend(Unit)
                }
            }
            context.contentResolver.registerContentObserver(collection, true, observer)

            trySend(Unit)

            awaitClose {
                context.contentResolver.unregisterContentObserver(observer)
            }
        }

 }
