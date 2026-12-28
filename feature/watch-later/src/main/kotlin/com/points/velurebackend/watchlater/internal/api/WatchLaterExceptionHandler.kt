package com.points.velurebackend.watchlater.internal.api

import com.points.velurebackend.watchlater.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.watchlater.internal.domain.WatchLaterErrorCode
import com.points.velurebackend.watchlater.internal.domain.WatchLaterException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice(basePackages = ["com.points.velurebackend.watchlater"])
@Order(0)
internal class WatchLaterExceptionHandler {

    @ExceptionHandler(WatchLaterException::class)
    fun handle(exception: WatchLaterException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(exception.errorCode.httpStatus()).body(
            ErrorResponse(
                code = "WATCH_LATER.${exception.errorCode.name}",
                description = exception.message,
                details = emptyList(),
                timestamp = OffsetDateTime.now(ZoneOffset.UTC)
            )
        )

    private fun WatchLaterErrorCode.httpStatus(): HttpStatus = when (this) {
        WatchLaterErrorCode.INVALID_REQUEST -> HttpStatus.BAD_REQUEST
        WatchLaterErrorCode.VIDEO_NOT_FOUND -> HttpStatus.NOT_FOUND
    }
}
