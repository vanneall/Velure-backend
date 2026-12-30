package com.points.velurebackend.watchlater.internal.errors

import com.points.velurebackend.core.api.errors.DomainException

internal sealed class WatchLaterDomainException(
    errorCode: WatchLaterErrorCode,
    message: String = errorCode.description,
    cause: Throwable? = null,
) : DomainException(message, WatchLaterErrorHost, errorCode, cause)

internal class WatchLaterVideoNotFoundException :
    WatchLaterDomainException(WatchLaterErrorCode.VIDEO_NOT_FOUND)

internal data class WatchLaterFieldError(val fieldName: String, val errorCode: WatchLaterErrorCode)

internal class WatchLaterValidationException(
    val fieldErrors: List<WatchLaterFieldError>,
) : WatchLaterDomainException(
    WatchLaterErrorCode.INVALID_REQUEST,
    fieldErrors.singleOrNull()?.errorCode?.description ?: WatchLaterErrorCode.INVALID_REQUEST.description,
)
