package com.points.velurebackend.api.handlers

import com.points.velurebackend.api.errors.ApplicationErrorHost
import com.points.velurebackend.auth.internal.api.generated.model.ErrorDetail
import com.points.velurebackend.auth.internal.api.generated.model.ErrorResponse
import jakarta.validation.ConstraintViolationException
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageConversionException
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.NoSuchElementException

@RestControllerAdvice
internal class ApplicationAdviceController {

    @ExceptionHandler(NullPointerException::class)
    fun handleNullPointer(): ResponseEntity<ErrorResponse> = badArgumentResponse()

    @ExceptionHandler(IllegalStateException::class)
    fun handleIllegalState(): ResponseEntity<ErrorResponse> = badArgumentResponse()

    @ExceptionHandler(HttpMessageConversionException::class)
    fun handleMessageConversion(): ResponseEntity<ErrorResponse> = badArgumentResponse()

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleMethodValidation(): ResponseEntity<ErrorResponse> = badArgumentResponse()

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotSupported(
        exception: HttpRequestMethodNotSupportedException
    ): ResponseEntity<ErrorResponse> = ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(
        errorResponse(
            code = "${ApplicationErrorHost.name}.METHOD_NOT_ALLOWED",
            description = "HTTP method ${exception.method} is not supported for this endpoint"
        )
    )

    @ExceptionHandler(NoSuchElementException::class)
    fun handleNotFound(exception: NoSuchElementException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(
            errorResponse(
                code = "${ApplicationErrorHost.name}.NOT_FOUND",
                description = exception.message ?: "Resource was not found"
            )
        )

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(
        exception: MethodArgumentNotValidException
    ): ResponseEntity<ErrorResponse> {
        val details = exception.bindingResult.fieldErrors.map { fieldError ->
            val fieldName = fieldError.field.toSnakeCase()

            ErrorDetail(
                code = "VALIDATION.FAILED",
                description = "Field $fieldName is invalid",
                fieldName = fieldName
            )
        }.distinctBy(ErrorDetail::fieldName)

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            errorResponse(
                code = "${ApplicationErrorHost.name}.VALIDATION_FAILED",
                description = "Request validation failed",
                details = details
            )
        )
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(
        exception: ConstraintViolationException
    ): ResponseEntity<ErrorResponse> {
        val details = exception.constraintViolations.map { violation ->
            val fieldName = violation.propertyPath.toString()
                .substringAfterLast('.')
                .toSnakeCase()

            ErrorDetail(
                code = "VALIDATION.FAILED",
                description = "Field $fieldName is invalid",
                fieldName = fieldName
            )
        }.distinctBy(ErrorDetail::fieldName)

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            errorResponse(
                code = "${ApplicationErrorHost.name}.VALIDATION_FAILED",
                description = "Request validation failed",
                details = details
            )
        )
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadableMessage(
        exception: HttpMessageNotReadableException
    ): ResponseEntity<ErrorResponse> {
        val fieldName = extractFieldName(exception)
        val details = fieldName?.let {
            listOf(
                ErrorDetail(
                    code = "VALIDATION.FAILED",
                    description = "Required field $it is missing or invalid",
                    fieldName = it
                )
            )
        } ?: emptyList()

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            errorResponse(
                code = "${ApplicationErrorHost.name}.VALIDATION_FAILED",
                description = "Request body is invalid",
                details = details
            )
        )
    }

    @ExceptionHandler(Exception::class)
    fun handleUnexpectedException(exception: Exception): ResponseEntity<ErrorResponse> {
        logger.error("Unexpected application error", exception)

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
            errorResponse(
                code = "${ApplicationErrorHost.name}.INTERNAL_ERROR",
                description = "Unexpected internal error"
            )
        )
    }

    private fun badArgumentResponse(): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            errorResponse(
                code = "${ApplicationErrorHost.name}.ILLEGAL_ARGUMENT",
                description = "Request contains a missing or invalid argument"
            )
        )

    private fun errorResponse(
        code: String,
        description: String,
        details: List<ErrorDetail> = emptyList()
    ): ErrorResponse = ErrorResponse(
        code = code,
        description = description,
        details = details,
        timestamp = OffsetDateTime.now(ZoneOffset.UTC)
    )

    private fun extractFieldName(exception: HttpMessageNotReadableException): String? {
        val message = exception.mostSpecificCause.message ?: return null

        return Regex("JSON property ([a-zA-Z0-9_]+)").find(message)?.groupValues?.get(1)
            ?: Regex("property ([a-zA-Z0-9_]+)").find(message)?.groupValues?.get(1)
    }

    private fun String.toSnakeCase(): String = replace(
        Regex("([a-z])([A-Z])")
    ) {
        "${it.groupValues[1]}_${it.groupValues[2]}"
    }.lowercase()

    private companion object {
        val logger = LoggerFactory.getLogger(ApplicationAdviceController::class.java)
    }
}
