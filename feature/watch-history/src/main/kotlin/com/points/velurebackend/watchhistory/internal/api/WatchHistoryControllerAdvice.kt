package com.points.velurebackend.watchhistory.internal.api

import com.points.velurebackend.watchhistory.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.watchhistory.internal.domain.WatchHistoryErrorCode
import com.points.velurebackend.watchhistory.internal.domain.WatchHistoryException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice(basePackages = ["com.points.velurebackend.watchhistory"])
@Order(0)
internal class WatchHistoryControllerAdvice {

    @ExceptionHandler(WatchHistoryException::class)
    fun handle(exception: WatchHistoryException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(exception.errorCode.httpStatus()).body(
            ErrorResponse(
                code = "WATCH_HISTORY.${exception.errorCode.name}",
                description = exception.message,
                details = emptyList(),
                timestamp = OffsetDateTime.now(ZoneOffset.UTC)
            )
        )

    private fun WatchHistoryErrorCode.httpStatus(): HttpStatus = when (this) {
        WatchHistoryErrorCode.INVALID_REQUEST -> HttpStatus.BAD_REQUEST
        WatchHistoryErrorCode.VIDEO_NOT_FOUND -> HttpStatus.NOT_FOUND
    }
}
