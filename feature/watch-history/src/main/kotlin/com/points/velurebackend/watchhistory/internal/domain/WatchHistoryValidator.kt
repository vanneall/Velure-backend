package com.points.velurebackend.watchhistory.internal.domain

import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryErrorCode
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryFieldError
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryValidationException
import org.springframework.stereotype.Component

@Component
internal class WatchHistoryValidator {

    fun validatePosition(positionSeconds: Long) {
        if (positionSeconds < 0) {
            throw WatchHistoryValidationException(
                listOf(WatchHistoryFieldError("position_seconds", WatchHistoryErrorCode.INVALID_POSITION))
            )
        }
    }

    fun validateFilters(limit: Int, query: String? = null, genre: String? = null) {
        val errors = buildList {
            if (limit > MAX_LIMIT) add(WatchHistoryFieldError("limit", WatchHistoryErrorCode.INVALID_LIMIT))
            if (query != null && query.length > MAX_QUERY_LENGTH) {
                add(WatchHistoryFieldError("query", WatchHistoryErrorCode.QUERY_TOO_LONG))
            }
            if (genre != null && genre.length > MAX_GENRE_LENGTH) {
                add(WatchHistoryFieldError("genre", WatchHistoryErrorCode.GENRE_TOO_LONG))
            }
        }
        if (errors.isNotEmpty()) throw WatchHistoryValidationException(errors)
    }

    private companion object {
        const val MAX_LIMIT = 100
        const val MAX_QUERY_LENGTH = 255
        const val MAX_GENRE_LENGTH = 100
    }
}
