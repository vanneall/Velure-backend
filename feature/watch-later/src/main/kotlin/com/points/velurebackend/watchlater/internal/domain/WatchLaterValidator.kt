package com.points.velurebackend.watchlater.internal.domain

import com.points.velurebackend.watchlater.internal.errors.WatchLaterErrorCode
import com.points.velurebackend.watchlater.internal.errors.WatchLaterFieldError
import com.points.velurebackend.watchlater.internal.errors.WatchLaterValidationException
import org.springframework.stereotype.Component

@Component
internal class WatchLaterValidator {

    fun validateFilters(query: String? = null, genre: String? = null) {
        val errors = buildList {
            if (query != null && query.length > MAX_QUERY_LENGTH) {
                add(WatchLaterFieldError("query", WatchLaterErrorCode.QUERY_TOO_LONG))
            }
            if (genre != null && genre.length > MAX_GENRE_LENGTH) {
                add(WatchLaterFieldError("genre", WatchLaterErrorCode.GENRE_TOO_LONG))
            }
        }
        if (errors.isNotEmpty()) throw WatchLaterValidationException(errors)
    }

    private companion object {
        const val MAX_QUERY_LENGTH = 255
        const val MAX_GENRE_LENGTH = 100
    }
}
