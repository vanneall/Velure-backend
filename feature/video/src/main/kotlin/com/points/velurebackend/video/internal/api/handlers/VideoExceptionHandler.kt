package com.points.velurebackend.video.internal.api.handlers

import com.points.velurebackend.video.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.video.internal.domain.errors.VideoErrorCode
import com.points.velurebackend.video.internal.domain.errors.VideoErrorHost
import com.points.velurebackend.video.internal.domain.errors.VideoException
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice(basePackages = ["com.points.velurebackend.video"])
@Order(Ordered.HIGHEST_PRECEDENCE)
internal class VideoExceptionHandler {

    @ExceptionHandler(VideoException::class)
    fun handleVideoException(exception: VideoException): ResponseEntity<ErrorResponse> {
        if (exception.errorCode == VideoErrorCode.STORAGE_UNAVAILABLE) {
            logger.error("Video storage operation failed", exception)
        }

        return ResponseEntity.status(exception.errorCode.toHttpStatus()).body(
            ErrorResponse(
                code = "${VideoErrorHost.name}.${exception.errorCode.name}",
                description = exception.message,
                details = emptyList(),
                timestamp = OffsetDateTime.now(ZoneOffset.UTC)
            )
        )
    }

    private fun VideoErrorCode.toHttpStatus(): HttpStatus = when (this) {
        VideoErrorCode.INVALID_REQUEST,
        VideoErrorCode.INVALID_PARTS -> HttpStatus.BAD_REQUEST
        VideoErrorCode.NOT_FOUND -> HttpStatus.NOT_FOUND
        VideoErrorCode.INVALID_STATE -> HttpStatus.CONFLICT
        VideoErrorCode.PROCESSING_FAILED -> HttpStatus.UNPROCESSABLE_ENTITY
        VideoErrorCode.STORAGE_UNAVAILABLE -> HttpStatus.BAD_GATEWAY
    }

    private companion object {
        val logger = LoggerFactory.getLogger(VideoExceptionHandler::class.java)
    }
}
