package com.points.velurebackend.video.internal.domain.errors

internal class VideoException(
    val errorCode: VideoErrorCode,
    override val message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
