package com.mdxam.cameramobile.domain.repository

import com.mdxam.cameramobile.domain.entity.MediaFile
import kotlinx.coroutines.flow.Flow

interface MediaRepository {

    fun getAllMediaFiles(): Flow<List<MediaFile>>

    suspend fun getMediaFileByUri(uri: String): MediaFile?

    suspend fun deleteMediaFile(uri: String): Boolean
}