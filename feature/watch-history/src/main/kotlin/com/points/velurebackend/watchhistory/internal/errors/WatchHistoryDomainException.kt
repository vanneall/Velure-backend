package com.points.velurebackend.watchhistory.internal.errors

import com.points.velurebackend.core.api.errors.DomainException

internal sealed class WatchHistoryDomainException(
    errorCode: WatchHistoryErrorCode,
    message: String = errorCode.description,
    cause: Throwable? = null,
) : DomainException(message, WatchHistoryErrorHost, errorCode, cause)

internal class WatchHistoryVideoNotFoundException :
    WatchHistoryDomainException(WatchHistoryErrorCode.VIDEO_NOT_FOUND)

internal data class WatchHistoryFieldError(val fieldName: String, val errorCode: WatchHistoryErrorCode)

internal class WatchHistoryValidationException(
    val fieldErrors: List<WatchHistoryFieldError>,
) : WatchHistoryDomainException(
    WatchHistoryErrorCode.INVALID_REQUEST,
    fieldErrors.singleOrNull()?.errorCode?.description ?: WatchHistoryErrorCode.INVALID_REQUEST.description,
)
