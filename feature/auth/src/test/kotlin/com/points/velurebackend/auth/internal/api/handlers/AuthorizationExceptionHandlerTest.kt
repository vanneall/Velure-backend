package com.points.velurebackend.auth.internal.api.handlers

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.auth.internal.domain.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AuthorizationExceptionHandlerTest {

    private val handler = AuthorizationExceptionHandler()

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
    fun `missing user keeps the existing authentication error response`() {
        val exception = assertFailsWith<AuthException> { CurrentUserProvider().requireId() }
        val response = handler.handleAuthException(exception)

        assertEquals(400, response.statusCode.value())
        assertEquals("AUTH.ILLEGAL_ARGUMENT", response.body?.code)
        assertEquals("Authentication required", response.body?.description)
    }
}
