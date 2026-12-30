package com.points.velurebackend.auth.internal

import com.points.velurebackend.auth.internal.errors.AuthDomainException
import com.points.velurebackend.auth.internal.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.errors.AuthErrorHost
import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

internal inline fun <reified T : AuthDomainException> assertAuthError(
    code: AuthErrorCode,
    message: String = code.description,
    block: () -> Unit,
): T {
    val error = assertFailsWith<T> { block() }
    assertSame(AuthErrorHost, error.errorHost)
    assertEquals(code, error.errorCode)
    assertEquals("AUTH.${code.name}", ErrorCodeFactory.create(error.errorHost, error.errorCode))
    assertEquals(message, error.message)
    return error
}
