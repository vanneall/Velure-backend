package com.points.velurebackend.auth.internal.api

import com.points.velurebackend.auth.internal.errors.AuthValidationException
import com.points.velurebackend.auth.internal.errors.EmailAlreadyExistsException
import com.points.velurebackend.auth.internal.errors.InvalidCredentialsException
import com.points.velurebackend.auth.internal.errors.InvalidRefreshTokenException
import com.points.velurebackend.auth.internal.errors.InvalidSessionException
import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.core.api.errors.ErrorDetail
import com.points.velurebackend.core.api.errors.ErrorResponse
import com.points.velurebackend.core.api.errors.ErrorResponseFactory
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice(basePackages = ["com.points.velurebackend.auth"])
@Order(0)
internal class AuthorizationControllerAdvice {

    @ExceptionHandler(AuthValidationException::class)
    fun handleValidation(exception: AuthValidationException): ResponseEntity<ErrorResponse> {
        val details = exception.fieldErrors.map { error ->
            ErrorDetail(
                code = ErrorCodeFactory.create(exception.errorHost, error.errorCode),
                description = error.description,
                fieldName = error.fieldName,
            )
        }
        return ResponseEntity.badRequest().body(ErrorResponseFactory.create(exception, details))
    }

    @ExceptionHandler(EmailAlreadyExistsException::class)
    fun handleEmailAlreadyExists(exception: EmailAlreadyExistsException) =
        ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(InvalidCredentialsException::class)
    fun handleInvalidCredentials(exception: InvalidCredentialsException) =
        unauthorized(ErrorResponseFactory.create(exception))

    @ExceptionHandler(InvalidRefreshTokenException::class)
    fun handleInvalidRefreshToken(exception: InvalidRefreshTokenException) =
        unauthorized(ErrorResponseFactory.create(exception))

    @ExceptionHandler(InvalidSessionException::class)
    fun handleInvalidSession(exception: InvalidSessionException) =
        unauthorized(ErrorResponseFactory.create(exception))

    private fun unauthorized(error: ErrorResponse) = ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
        .body(error)
}
