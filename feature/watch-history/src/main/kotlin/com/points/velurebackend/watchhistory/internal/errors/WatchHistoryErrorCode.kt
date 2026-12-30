package com.points.velurebackend.watchhistory.internal.errors

import com.points.velurebackend.core.api.errors.ErrorCode

internal enum class WatchHistoryErrorCode(val description: String) : ErrorCode {
    INVALID_REQUEST("Watch history request validation failed"),
    VIDEO_NOT_FOUND("Video was not found"),
    INVALID_POSITION("Watch position must be non-negative"),
    INVALID_LIMIT("Limit must not exceed 100"),
    QUERY_TOO_LONG("Search query is too long"),
    GENRE_TOO_LONG("Genre is too long"),
}
