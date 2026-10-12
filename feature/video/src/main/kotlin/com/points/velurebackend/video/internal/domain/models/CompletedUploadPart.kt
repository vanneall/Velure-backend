package com.points.velurebackend.video.internal.domain.models

internal data class CompletedUploadPart(
    val partNumber: Int,
    val etag: String
)
