package com.points.velurebackend.watchlater.internal.errors

import com.points.velurebackend.core.api.errors.ErrorCode

internal enum class WatchLaterErrorCode(val description: String) : ErrorCode {
    INVALID_REQUEST("Watch later request validation failed"),
    VIDEO_NOT_FOUND("Video was not found"),
    INVALID_SIZE("Size must not exceed 100"),
    QUERY_TOO_LONG("Search query is too long"),
    GENRE_TOO_LONG("Genre is too long"),
}
