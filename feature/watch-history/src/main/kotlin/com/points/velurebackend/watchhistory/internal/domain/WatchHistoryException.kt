package com.points.velurebackend.watchhistory.internal.domain

internal class WatchHistoryException(
    val errorCode: WatchHistoryErrorCode,
    override val message: String
) : RuntimeException(message)

internal enum class WatchHistoryErrorCode {
    INVALID_REQUEST,
    VIDEO_NOT_FOUND
}
