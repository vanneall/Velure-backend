package com.points.velurebackend.user.internal.api.handlers

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.core.api.errors.ErrorDetail
import com.points.velurebackend.core.api.errors.ErrorResponse
import com.points.velurebackend.core.api.errors.ErrorResponseFactory
import com.points.velurebackend.user.internal.errors.UserEmailAlreadyExistsException
import com.points.velurebackend.user.internal.errors.UserErrorCode
import com.points.velurebackend.user.internal.errors.UserImageTooLargeException
import com.points.velurebackend.user.internal.errors.UserNotFoundException
import com.points.velurebackend.user.internal.errors.UserValidationException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException

@RestControllerAdvice(basePackages = ["com.points.velurebackend.user"])
@Order(0)
internal class UserControllerAdvice {

    @ExceptionHandler(UserNotFoundException::class)
    fun handleNotFound(exception: UserNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(UserEmailAlreadyExistsException::class)
    fun handleEmailConflict(exception: UserEmailAlreadyExistsException) =
        ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(UserValidationException::class)
    fun handleValidation(exception: UserValidationException): ResponseEntity<ErrorResponse> {
        val details = exception.fieldErrors.map { error ->
            ErrorDetail(
                code = ErrorCodeFactory.create(exception.errorHost, error.errorCode),
                description = error.errorCode.description,
                fieldName = error.fieldName,
            )
        }
        return ResponseEntity.badRequest().body(ErrorResponseFactory.create(exception, details))
    }

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleUploadLimit(exception: MaxUploadSizeExceededException) =
        handleImageTooLarge(UserImageTooLargeException(exception))

    @ExceptionHandler(UserImageTooLargeException::class)
    fun handleImageTooLarge(exception: UserImageTooLargeException): ResponseEntity<ErrorResponse> {
        val detail = ErrorDetail(
            code = ErrorCodeFactory.create(exception.errorHost, UserErrorCode.IMAGE_TOO_LARGE),
            description = exception.message,
            fieldName = "file",
        )
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
            .body(ErrorResponseFactory.create(exception, listOf(detail)))
    }
}
