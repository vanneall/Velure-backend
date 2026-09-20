package com.points.velurebackend.auth.internal.api.handlers

import com.points.velurebackend.auth.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.auth.internal.domain.errors.AuthErrorHost
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice
internal class ApiExceptionHandler {

    @ExceptionHandler(AuthException::class)
    fun handleAuthException(exception: AuthException): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            errorResponse(
                code = "${AuthErrorHost.name}.${exception.errorCode.name}",
                description = exception.message
            )
        )
    }

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleIllegalArgument(exception: IllegalArgumentException): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            errorResponse(
                code = "${AuthErrorHost.name}.ILLEGAL_ARGUMENT",
                description = exception.message ?: "Request argument is invalid"
            )
        )
    }

    private fun errorResponse(
        code: String,
        description: String
    ) = ErrorResponse(
        code = code,
        description = description,
        details = emptyList(),
        timestamp = OffsetDateTime.now(ZoneOffset.UTC)
    )
}
