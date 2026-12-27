package com.mdxam.cameramobile.domain.usecase

import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class GetLatestMediaFileUseCase @Inject constructor(
    private val mediaRepository: MediaRepository
) {
    operator fun invoke(): Flow<MediaFile?> =
        mediaRepository.getAllMediaFiles().map { it.firstOrNull() }
}