package com.points.velurebackend.auth.internal.api.handlers

import com.points.velurebackend.auth.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.auth.internal.domain.errors.AuthErrorHost
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import org.springframework.core.annotation.Order
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice(basePackages = ["com.points.velurebackend.auth"])
@Order(0)
internal class AuthorizationControllerAdvice {

    @ExceptionHandler(AuthException::class)
    fun handleAuthException(exception: AuthException): ResponseEntity<ErrorResponse> =
        ResponseEntity.badRequest().body(
            ErrorResponse(
                code = "${AuthErrorHost.name}.${exception.errorCode.name}",
                description = exception.message,
                details = emptyList(),
                timestamp = OffsetDateTime.now(ZoneOffset.UTC),
            )
        )
}
