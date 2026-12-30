package com.points.velurebackend.watchhistory.internal.domain

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryErrorCode
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryErrorHost
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryFieldError
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryValidationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class WatchHistoryValidatorTest {
    private val validator = WatchHistoryValidator()

    @Test
    fun `valid boundaries and empty pagination`() {
        validator.validatePosition(0)
        validator.validatePosition(Long.MAX_VALUE)
        validator.validateFilters(100, "q".repeat(255), "g".repeat(100))
        validator.validateFilters(0)
        validator.validateFilters(Int.MIN_VALUE)
    }

    @Test
    fun `negative position identifies position seconds`() {
        assertField("position_seconds", WatchHistoryErrorCode.INVALID_POSITION) { validator.validatePosition(-1) }
    }

    @Test
    fun `individual filters report their own reason`() {
        assertField("limit", WatchHistoryErrorCode.INVALID_LIMIT) { validator.validateFilters(101) }
        assertField("query", WatchHistoryErrorCode.QUERY_TOO_LONG) { validator.validateFilters(1, "q".repeat(256)) }
        assertField("genre", WatchHistoryErrorCode.GENRE_TOO_LONG) { validator.validateFilters(1, genre = "g".repeat(101)) }
    }

    @Test
    fun `all invalid filters are included once in request order`() {
        val error = assertFailsWith<WatchHistoryValidationException> {
            validator.validateFilters(101, "q".repeat(256), "g".repeat(101))
        }
        assertSame(WatchHistoryErrorHost, error.errorHost)
        assertEquals("WATCH_HISTORY.INVALID_REQUEST", ErrorCodeFactory.create(error.errorHost, error.errorCode))
        assertEquals("Watch history request validation failed", error.message)
        assertEquals(listOf(
            WatchHistoryFieldError("limit", WatchHistoryErrorCode.INVALID_LIMIT),
            WatchHistoryFieldError("query", WatchHistoryErrorCode.QUERY_TOO_LONG),
            WatchHistoryFieldError("genre", WatchHistoryErrorCode.GENRE_TOO_LONG),
        ), error.fieldErrors)
    }

    private fun assertField(name: String, code: WatchHistoryErrorCode, action: () -> Unit) {
        val error = assertFailsWith<WatchHistoryValidationException>(block = action)
        assertEquals(WatchHistoryErrorCode.INVALID_REQUEST, error.errorCode)
        assertEquals(code.description, error.message)
        assertEquals(listOf(WatchHistoryFieldError(name, code)), error.fieldErrors)
    }
}
