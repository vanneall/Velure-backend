package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.api.generated.model.ErrorResponse
import com.points.velurebackend.actor.internal.domain.ActorErrorCode
import com.points.velurebackend.actor.internal.domain.ActorException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice(basePackages = ["com.points.velurebackend.actor"])
internal class ActorExceptionHandler {
    @ExceptionHandler(ActorException::class)
    fun handle(exception: ActorException): ResponseEntity<ErrorResponse> = ResponseEntity
        .status(when (exception.errorCode) {
            ActorErrorCode.INVALID_REQUEST -> HttpStatus.BAD_REQUEST
            ActorErrorCode.NOT_FOUND, ActorErrorCode.VIDEO_NOT_FOUND -> HttpStatus.NOT_FOUND
        })
        .body(ErrorResponse(
            code = "ACTOR.${exception.errorCode.name}", description = exception.message,
            details = emptyList(), timestamp = OffsetDateTime.now(ZoneOffset.UTC)
        ))
}
