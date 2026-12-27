package com.mdxam.cameramobile.data.local

data class MediaFileDto(
    val uri: String,
    val isVideo: Boolean,
    val createdAt: Long,
    val duration: Long?
)
