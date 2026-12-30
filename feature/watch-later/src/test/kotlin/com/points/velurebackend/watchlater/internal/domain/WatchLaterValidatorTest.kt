package com.points.velurebackend.watchlater.internal.domain

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.watchlater.internal.errors.WatchLaterErrorCode
import com.points.velurebackend.watchlater.internal.errors.WatchLaterErrorHost
import com.points.velurebackend.watchlater.internal.errors.WatchLaterFieldError
import com.points.velurebackend.watchlater.internal.errors.WatchLaterValidationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class WatchLaterValidatorTest {
    private val validator = WatchLaterValidator()

    @Test
    fun `valid filter boundaries`() {
        validator.validateFilters("q".repeat(255), "g".repeat(100))
        validator.validateFilters()
    }

    @Test
    fun `individual filters report their own reason`() {
        assertField("query", WatchLaterErrorCode.QUERY_TOO_LONG) { validator.validateFilters("q".repeat(256)) }
        assertField("genre", WatchLaterErrorCode.GENRE_TOO_LONG) { validator.validateFilters(genre = "g".repeat(101)) }
    }

    @Test
    fun `all invalid filters are included once in request order`() {
        val error = assertFailsWith<WatchLaterValidationException> {
            validator.validateFilters("q".repeat(256), "g".repeat(101))
        }
        assertSame(WatchLaterErrorHost, error.errorHost)
        assertEquals("WATCH_LATER.INVALID_REQUEST", ErrorCodeFactory.create(error.errorHost, error.errorCode))
        assertEquals("Watch later request validation failed", error.message)
        assertEquals(listOf(
            WatchLaterFieldError("query", WatchLaterErrorCode.QUERY_TOO_LONG),
            WatchLaterFieldError("genre", WatchLaterErrorCode.GENRE_TOO_LONG),
        ), error.fieldErrors)
    }

    private fun assertField(name: String, code: WatchLaterErrorCode, action: () -> Unit) {
        val error = assertFailsWith<WatchLaterValidationException>(block = action)
        assertEquals(WatchLaterErrorCode.INVALID_REQUEST, error.errorCode)
        assertEquals(code.description, error.message)
        assertEquals(listOf(WatchLaterFieldError(name, code)), error.fieldErrors)
    }
}
