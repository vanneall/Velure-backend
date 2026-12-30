package com.points.velurebackend.watchlater.internal.api

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.core.api.errors.ErrorDetail
import com.points.velurebackend.core.api.errors.ErrorResponse
import com.points.velurebackend.core.api.errors.ErrorResponseFactory
import com.points.velurebackend.watchlater.internal.errors.WatchLaterValidationException
import com.points.velurebackend.watchlater.internal.errors.WatchLaterVideoNotFoundException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice(basePackages = ["com.points.velurebackend.watchlater"])
@Order(0)
internal class WatchLaterControllerAdvice {

    @ExceptionHandler(WatchLaterVideoNotFoundException::class)
    fun handleVideoNotFound(exception: WatchLaterVideoNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(WatchLaterValidationException::class)
    fun handleValidation(exception: WatchLaterValidationException): ResponseEntity<ErrorResponse> {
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
