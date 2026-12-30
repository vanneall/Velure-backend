package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.errors.ActorNotFoundException
import com.points.velurebackend.actor.internal.errors.ActorValidationException
import com.points.velurebackend.actor.internal.errors.ActorVideoNotFoundException
import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.core.api.errors.ErrorDetail
import com.points.velurebackend.core.api.errors.ErrorResponse
import com.points.velurebackend.core.api.errors.ErrorResponseFactory
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice(basePackages = ["com.points.velurebackend.actor"])
@Order(0)
internal class ActorControllerAdvice {

    @ExceptionHandler(ActorNotFoundException::class)
    fun handleActorNotFound(exception: ActorNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(ActorVideoNotFoundException::class)
    fun handleActorVideoNotFound(exception: ActorVideoNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(ActorValidationException::class)
    fun handleActorValidation(exception: ActorValidationException): ResponseEntity<ErrorResponse> {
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
