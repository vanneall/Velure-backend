package com.points.velurebackend.auth.internal.api.handlers

import com.points.velurebackend.auth.internal.domain.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthorizationControllerAdviceTest {

    private val handler = AuthorizationControllerAdvice()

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
}
