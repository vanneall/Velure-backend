package com.points.velurebackend.review.internal.api

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.core.api.errors.ErrorDetail
import com.points.velurebackend.core.api.errors.ErrorResponse
import com.points.velurebackend.core.api.errors.ErrorResponseFactory
import com.points.velurebackend.review.internal.errors.ReviewAlreadyExistsException
import com.points.velurebackend.review.internal.errors.ReviewValidationException
import com.points.velurebackend.review.internal.errors.ReviewVideoNotFoundException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice(basePackages = ["com.points.velurebackend.review"])
@Order(0)
internal class ReviewControllerAdvice {

    @ExceptionHandler(ReviewVideoNotFoundException::class)
    fun handleVideoNotFound(exception: ReviewVideoNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(ReviewAlreadyExistsException::class)
    fun handleAlreadyExists(exception: ReviewAlreadyExistsException) =
        ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(ReviewValidationException::class)
    fun handleValidation(exception: ReviewValidationException): ResponseEntity<ErrorResponse> {
        val details = exception.fieldErrors.map { error ->
            ErrorDetail(
                code = ErrorCodeFactory.create(exception.errorHost, error.errorCode),
                description = error.errorCode.description,
                fieldName = error.fieldName,
            )
        }
        return ResponseEntity.badRequest().body(ErrorResponseFactory.create(exception, details))
    }
}
