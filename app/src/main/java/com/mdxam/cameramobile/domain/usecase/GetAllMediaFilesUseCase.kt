package com.mdxam.cameramobile.domain.usecase

import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetAllMediaFilesUseCase @Inject constructor(
    private val mediaRepository: MediaRepository
) {

    operator fun invoke() : Flow<List<MediaFile>> {
        return mediaRepository.getAllMediaFiles()
    }
}