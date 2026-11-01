package com.points.velurebackend.auth.internal.api.handlers

import com.points.velurebackend.auth.internal.domain.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import kotlin.test.Test
import kotlin.test.assertEquals

class ApiExceptionHandlerTest {

    private val handler = ApiExceptionHandler()

    @Test
    fun `auth exception returns bad request error`() {
        val response = handler.handleAuthException(
            AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Invalid credentials")
        )

        assertEquals(400, response.statusCode.value())
        assertEquals("AUTH.INVALID_CREDENTIALS", response.body?.code)
        assertEquals("Invalid credentials", response.body?.description)
        assertEquals(emptyList(), response.body?.details)
    }

    @Test
    fun `illegal argument returns bad request error`() {
        val response = handler.handleIllegalArgument(IllegalArgumentException("Invalid argument"))

        assertEquals(400, response.statusCode.value())
        assertEquals("AUTH.ILLEGAL_ARGUMENT", response.body?.code)
        assertEquals("Invalid argument", response.body?.description)
    }

    @Test
    fun `not found exception returns not found error`() {
        val response = handler.handleNotFound(NoSuchElementException("Entity was not found"))

        assertEquals(404, response.statusCode.value())
        assertEquals("AUTH.NOT_FOUND", response.body?.code)
        assertEquals("Entity was not found", response.body?.description)
    }
}
