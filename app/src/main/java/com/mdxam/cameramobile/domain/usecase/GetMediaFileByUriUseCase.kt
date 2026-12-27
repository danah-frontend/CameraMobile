package com.mdxam.cameramobile.domain.usecase

import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetMediaFileByUriUseCase @Inject constructor(
    private val mediaRepository: MediaRepository
) {

    suspend operator fun invoke(uri : String) : MediaFile? {
        return mediaRepository.getMediaFileByUri(uri)
    }
}