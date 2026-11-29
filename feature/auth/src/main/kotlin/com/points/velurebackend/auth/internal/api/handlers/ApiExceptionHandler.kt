package com.points.velurebackend.auth.internal.api.handlers

import com.points.velurebackend.auth.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.auth.internal.api.generated.model.ErrorDetail
import com.points.velurebackend.auth.internal.domain.errors.AuthErrorHost
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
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

    @ExceptionHandler(NoSuchElementException::class)
    fun handleNotFound(exception: NoSuchElementException): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
            errorResponse(
                code = "${AuthErrorHost.name}.NOT_FOUND",
                description = exception.message ?: "Entity was not found"
            )
        )
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValid(exception: MethodArgumentNotValidException): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            errorResponse(
                code = "${AuthErrorHost.name}.VALIDATION_ERROR",
                description = "Request validation failed",
                details = exception.bindingResult.fieldErrors.map { error ->
                    ErrorDetail(
                        code = "${AuthErrorHost.name}.VALIDATION_ERROR",
                        description = error.defaultMessage ?: "Field ${error.field} is invalid",
                        fieldName = error.field,
                    )
                }
            )
        )
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleMethodArgumentTypeMismatch(
        exception: MethodArgumentTypeMismatchException
    ): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            errorResponse(
                code = "${AuthErrorHost.name}.TYPE_MISMATCH",
                description = "Request parameter ${exception.name} has an invalid type"
            )
        )
    }

    private fun errorResponse(
        code: String,
        description: String,
        details: List<ErrorDetail> = emptyList(),
    ) = ErrorResponse(
        code = code,
        description = description,
        details = details,
        timestamp = OffsetDateTime.now(ZoneOffset.UTC)
    )
}
