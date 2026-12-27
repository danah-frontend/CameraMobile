package com.mdxam.cameramobile.data.repository

import com.mdxam.cameramobile.data.local.MediaStoreManager
import com.mdxam.cameramobile.data.mapper.toEntity
import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class MediaRepositoryImpl @Inject constructor(

    private val mediaStoreManager: MediaStoreManager

) : MediaRepository {
    override fun getAllMediaFiles(): Flow<List<MediaFile>> {

        return mediaStoreManager.getAllMediaFiles().map{ files ->
            files.map{file ->
                file.toEntity()
            }
        }
    }

    override suspend fun getMediaFileByUri(uri: String): MediaFile? {

        return mediaStoreManager.getMediaFileByUri(uri)?.toEntity()
    }

    override suspend fun deleteMediaFile(uri: String): Boolean {
        return mediaStoreManager.deleteMediaFile(uri)
    }
}