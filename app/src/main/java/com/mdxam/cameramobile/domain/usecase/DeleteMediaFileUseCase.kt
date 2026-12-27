package com.mdxam.cameramobile.domain.usecase

import com.mdxam.cameramobile.domain.repository.MediaRepository
import javax.inject.Inject

class DeleteMediaFileUseCase @Inject constructor(
    private val mediaRepository: MediaRepository
) {
    suspend operator fun invoke(uri: String): Boolean =
        mediaRepository.deleteMediaFile(uri)
}