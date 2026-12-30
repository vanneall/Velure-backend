package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.core.api.errors.ErrorResponse
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RestControllerAdvice(basePackages = ["com.points.velurebackend.actor"])
@Order(0)
internal class ActorControllerAdvice {

    // Keep the published v1 code for missing actors and related resources.
    @ExceptionHandler(NoSuchElementException::class)
    fun handleNotFound() = ResponseEntity.status(HttpStatus.NOT_FOUND).body(
        ErrorResponse("AUTH.NOT_FOUND", "Resource was not found", emptyList(), OffsetDateTime.now(ZoneOffset.UTC))
    )
}
