package com.mdxam.cameramobile.domain.entity

data class MediaFile(
    val uri : String,
    val type : MediaType,
    val createdAt : Long,
    val duration : Long? = null
)

enum class MediaType {
    PHOTO,
    VIDEO
}
