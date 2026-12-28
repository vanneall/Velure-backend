package com.points.velurebackend.review.internal.api

import com.points.velurebackend.review.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.review.internal.domain.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.domain.errors.ReviewException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice(basePackages = ["com.points.velurebackend.review"])
@Order(0)
internal class ReviewExceptionHandler {

    @ExceptionHandler(ReviewException::class)
    fun handle(exception: ReviewException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(exception.errorCode.httpStatus()).body(
            ErrorResponse(
                code = "REVIEW.${exception.errorCode.name}",
                description = exception.message,
                details = emptyList(),
                timestamp = OffsetDateTime.now(ZoneOffset.UTC)
            )
        )

    private fun ReviewErrorCode.httpStatus(): HttpStatus = when (this) {
        ReviewErrorCode.VIDEO_NOT_FOUND -> HttpStatus.NOT_FOUND
    }
}
