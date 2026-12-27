package com.mdxam.cameramobile.data.mapper

import com.mdxam.cameramobile.data.local.MediaFileDto
import com.mdxam.cameramobile.domain.entity.MediaFile
import com.mdxam.cameramobile.domain.entity.MediaType

fun MediaFileDto.toEntity() : MediaFile{
    return MediaFile(
        uri = uri,
        type = if(isVideo) MediaType.VIDEO else MediaType.PHOTO,
        createdAt = createdAt,
        duration = duration
    )
}