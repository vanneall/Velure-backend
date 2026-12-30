package com.points.velurebackend.watchhistory.internal.api

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.core.api.errors.ErrorDetail
import com.points.velurebackend.core.api.errors.ErrorResponse
import com.points.velurebackend.core.api.errors.ErrorResponseFactory
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryValidationException
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryVideoNotFoundException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice(basePackages = ["com.points.velurebackend.watchhistory"])
@Order(0)
internal class WatchHistoryControllerAdvice {

    @ExceptionHandler(WatchHistoryVideoNotFoundException::class)
    fun handleVideoNotFound(exception: WatchHistoryVideoNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(WatchHistoryValidationException::class)
    fun handleValidation(exception: WatchHistoryValidationException): ResponseEntity<ErrorResponse> {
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
