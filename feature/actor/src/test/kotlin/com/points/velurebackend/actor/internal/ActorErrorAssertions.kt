package com.points.velurebackend.actor.internal

import com.points.velurebackend.actor.internal.errors.ActorDomainException
import com.points.velurebackend.actor.internal.errors.ActorErrorCode
import com.points.velurebackend.actor.internal.errors.ActorErrorHost
import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

internal inline fun <reified T : ActorDomainException> assertActorError(
    code: ActorErrorCode,
    message: String = code.description,
    block: () -> Unit,
): T {
    val exception = assertFailsWith<T> { block() }
    assertSame(ActorErrorHost, exception.errorHost)
    assertEquals(code, exception.errorCode)
    assertEquals("ACTOR.${code.name}", ErrorCodeFactory.create(exception.errorHost, exception.errorCode))
    assertEquals(message, exception.message)
    return exception
}
