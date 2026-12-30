package com.points.velurebackend.review.internal

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.review.internal.errors.ReviewDomainException
import com.points.velurebackend.review.internal.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.errors.ReviewErrorHost
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

internal inline fun <reified T : ReviewDomainException> assertReviewError(
    code: ReviewErrorCode,
    block: () -> Unit,
): T {
    val error = assertFailsWith<T> { block() }
    assertSame(ReviewErrorHost, error.errorHost)
    assertEquals(code, error.errorCode)
    assertEquals("REVIEW.${code.name}", ErrorCodeFactory.create(error.errorHost, error.errorCode))
    assertEquals(code.description, error.message)
    return error
}
