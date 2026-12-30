package com.points.velurebackend.video.internal.api.handlers

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.core.api.errors.ErrorDetail
import com.points.velurebackend.core.api.errors.ErrorHost
import com.points.velurebackend.core.api.errors.ErrorResponse
import com.points.velurebackend.core.api.errors.ErrorResponseFactory
import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.video.internal.errors.GenreNotFoundException
import com.points.velurebackend.video.internal.errors.VideoFieldError
import com.points.velurebackend.video.internal.errors.VideoInvalidPartsException
import com.points.velurebackend.video.internal.errors.VideoInvalidStateException
import com.points.velurebackend.video.internal.errors.VideoNotFoundException
import com.points.velurebackend.video.internal.errors.VideoProcessingException
import com.points.velurebackend.video.internal.errors.VideoStorageUnavailableException
import com.points.velurebackend.video.internal.errors.VideoValidationException
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice(basePackages = ["com.points.velurebackend.video"])
@Order(0)
internal class VideoControllerAdvice : Loggable() {

    @ExceptionHandler(VideoValidationException::class)
    fun handleValidation(exception: VideoValidationException) = ResponseEntity.badRequest().body(
        ErrorResponseFactory.create(exception, exception.fieldErrors.toDetails(exception.errorHost))
    )

    @ExceptionHandler(VideoInvalidPartsException::class)
    fun handleParts(exception: VideoInvalidPartsException) = ResponseEntity.badRequest().body(
        ErrorResponseFactory.create(exception, exception.fieldErrors.toDetails(exception.errorHost))
    )

    @ExceptionHandler(VideoNotFoundException::class)
    fun handleVideoNotFound(exception: VideoNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(GenreNotFoundException::class)
    fun handleGenreNotFound(exception: GenreNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(VideoInvalidStateException::class)
    fun handleState(exception: VideoInvalidStateException) =
        ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(VideoProcessingException::class)
    fun handleProcessing(exception: VideoProcessingException) =
        ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(VideoStorageUnavailableException::class)
    fun handleStorage(exception: VideoStorageUnavailableException): ResponseEntity<ErrorResponse> {
        logger.error(exception) { "Video storage operation failed" }
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(ErrorResponseFactory.create(exception))
    }

    private fun List<VideoFieldError>.toDetails(host: ErrorHost) = map { error ->
        ErrorDetail(
            code = ErrorCodeFactory.create(host, error.errorCode),
            description = error.errorCode.description,
            fieldName = error.fieldName,
        )
    }
}
