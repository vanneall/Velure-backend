package com.points.velurebackend.user.internal.api.handlers

import com.points.velurebackend.user.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.user.internal.domain.errors.UserErrorCode
import com.points.velurebackend.user.internal.domain.errors.UserException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice(basePackages = ["com.points.velurebackend.user"])
@Order(0)
internal class UserControllerAdvice {

    @ExceptionHandler(UserException::class)
    fun handle(exception: UserException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(exception.errorCode.httpStatus()).body(
            ErrorResponse(
                code = "USER.${exception.errorCode.name}",
                description = exception.message,
                details = emptyList(),
                timestamp = OffsetDateTime.now(ZoneOffset.UTC)
            )
        )

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleConstraintViolation(exception: DataIntegrityViolationException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.CONFLICT).body(
            ErrorResponse(
                code = "USER.EMAIL_ALREADY_EXISTS",
                description = "Email is already used by another account",
                details = emptyList(),
                timestamp = OffsetDateTime.now(ZoneOffset.UTC)
            )
        )

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleUploadTooLarge(exception: MaxUploadSizeExceededException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(
            ErrorResponse(
                code = "USER.INVALID_PROFILE",
                description = "Image must be no larger than 10 MB",
                details = emptyList(),
                timestamp = OffsetDateTime.now(ZoneOffset.UTC)
            )
        )

    private fun UserErrorCode.httpStatus(): HttpStatus = when (this) {
        UserErrorCode.EMAIL_ALREADY_EXISTS -> HttpStatus.CONFLICT
        UserErrorCode.USER_NOT_FOUND -> HttpStatus.NOT_FOUND
        UserErrorCode.INVALID_PROFILE -> HttpStatus.BAD_REQUEST
    }
}
