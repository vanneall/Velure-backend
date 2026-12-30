package com.points.velurebackend.video.internal.errors

import com.points.velurebackend.core.api.errors.DomainException

internal sealed class VideoDomainException(
    errorCode: VideoErrorCode,
    message: String = errorCode.description,
    cause: Throwable? = null,
) : DomainException(message, VideoErrorHost, errorCode, cause)

internal data class VideoFieldError(val fieldName: String, val errorCode: VideoErrorCode)

internal class VideoValidationException(val fieldErrors: List<VideoFieldError>) : VideoDomainException(
    VideoErrorCode.INVALID_REQUEST,
    fieldErrors.singleOrNull()?.errorCode?.description ?: VideoErrorCode.INVALID_REQUEST.description,
) {
    constructor(fieldName: String, code: VideoErrorCode) : this(listOf(VideoFieldError(fieldName, code)))
}

internal class VideoInvalidPartsException(
    val fieldErrors: List<VideoFieldError>,
    message: String = VideoErrorCode.INVALID_PARTS.description,
) : VideoDomainException(VideoErrorCode.INVALID_PARTS, message)

internal class VideoNotFoundException(message: String = VideoErrorCode.NOT_FOUND.description) :
    VideoDomainException(VideoErrorCode.NOT_FOUND, message)

internal class GenreNotFoundException : VideoDomainException(VideoErrorCode.NOT_FOUND, "Genre was not found")

internal class VideoInvalidStateException(message: String = VideoErrorCode.INVALID_STATE.description, cause: Throwable? = null) :
    VideoDomainException(VideoErrorCode.INVALID_STATE, message, cause)

internal class VideoProcessingException(message: String, cause: Throwable? = null) :
    VideoDomainException(VideoErrorCode.PROCESSING_FAILED, message, cause)

internal class VideoStorageUnavailableException(cause: Throwable) :
    VideoDomainException(VideoErrorCode.STORAGE_UNAVAILABLE, cause = cause)
