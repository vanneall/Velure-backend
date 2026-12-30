package com.points.velurebackend.core.api.errors

import java.time.OffsetDateTime
import java.time.ZoneOffset

object ErrorResponseFactory {
    fun create(
        exception: DomainException,
        details: List<ErrorDetail> = emptyList(),
    ): ErrorResponse = ErrorResponse(
        code = ErrorCodeFactory.create(exception.errorHost, exception.errorCode),
        description = exception.message,
        details = details,
        timestamp = OffsetDateTime.now(ZoneOffset.UTC),
    )
}
