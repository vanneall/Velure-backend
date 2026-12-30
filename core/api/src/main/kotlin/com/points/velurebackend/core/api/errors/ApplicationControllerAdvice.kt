package com.points.velurebackend.core.api.errors

import jakarta.validation.ConstraintViolationException
import jakarta.validation.ElementKind
import jakarta.validation.Path
import org.slf4j.LoggerFactory
import org.springframework.core.MethodParameter
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.validation.BindException
import org.springframework.validation.method.ParameterErrors
import org.springframework.web.bind.MissingRequestHeaderException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.HandlerMethod
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.support.MissingServletRequestPartException
import tools.jackson.core.JacksonException
import java.time.OffsetDateTime
import java.time.ZoneOffset
import org.springframework.web.ErrorResponse as SpringErrorResponse

@RestControllerAdvice(basePackages = ["com.points.velurebackend"])
@Order(Ordered.LOWEST_PRECEDENCE)
class ApplicationControllerAdvice {

    @ExceptionHandler(InvalidInputException::class)
    fun handleInvalidInput() = validationFailed(emptyList())

    @ExceptionHandler(BindException::class)
    fun handleBinding(exception: BindException) =
        validationFailed(exception.fieldErrors.map { it.field })

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleTypeMismatch(exception: MethodArgumentTypeMismatchException) =
        validationFailed(listOf(exception.name))

    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun handleMissingParameter(exception: MissingServletRequestParameterException) =
        validationFailed(listOf(exception.parameterName))

    @ExceptionHandler(MissingRequestHeaderException::class)
    fun handleMissingHeader(exception: MissingRequestHeaderException) =
        validationFailed(listOf(exception.headerName))

    @ExceptionHandler(MissingServletRequestPartException::class)
    fun handleMissingPart(exception: MissingServletRequestPartException) =
        validationFailed(listOf(exception.requestPartName))

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadableMessage(exception: HttpMessageNotReadableException): ResponseEntity<ErrorResponse> {
        val field = (exception.cause as? JacksonException)?.path?.lastOrNull()?.propertyName
        return validationFailed(listOfNotNull(field), ApplicationErrorCode.INVALID_BODY)
    }

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleMethodValidation(exception: HandlerMethodValidationException): ResponseEntity<ErrorResponse> {
        if (exception.isForReturnValue) return internalError(exception)

        return validationFailed(exception.parameterValidationResults.flatMap { result ->
            if (result is ParameterErrors) {
                result.fieldErrors.map { it.field }
            } else {
                listOfNotNull(result.methodParameter.requestName())
            }
        })
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(
        exception: ConstraintViolationException,
        handler: HandlerMethod,
    ): ResponseEntity<ErrorResponse> {
        val fields = exception.constraintViolations.mapNotNull { violation ->
            val path = violation.propertyPath
            if (path.firstOrNull()?.name != handler.method.name || path.any { it.kind == ElementKind.RETURN_VALUE }) {
                return internalError(exception)
            }
            // Generated @Validated APIs may expose arg0, arg1, ... instead of the HTTP names.
            val parameter = path.firstOrNull { it.kind == ElementKind.PARAMETER } as? Path.ParameterNode
            path.lastOrNull { it.kind == ElementKind.PROPERTY }?.name
                ?: parameter?.let { handler.methodParameters.getOrNull(it.parameterIndex)?.requestName() }
        }
        return validationFailed(fields)
    }

    @ExceptionHandler(MissingCurrentUserException::class)
    fun handleMissingCurrentUser() = statusResponse(HttpStatus.BAD_REQUEST, ApplicationErrorCode.MISSING_CURRENT_USER)

    @ExceptionHandler(AuthenticationException::class)
    fun handleUnauthorized() = statusResponse(HttpStatus.UNAUTHORIZED, ApplicationErrorCode.UNAUTHORIZED)

    @ExceptionHandler(AccessDeniedException::class)
    fun handleForbidden() = statusResponse(HttpStatus.FORBIDDEN, ApplicationErrorCode.FORBIDDEN)

    @ExceptionHandler(Exception::class)
    fun handleUnexpectedException(exception: Exception): ResponseEntity<ErrorResponse> {
        if (exception !is SpringErrorResponse) return internalError(exception)

        val status = HttpStatus.resolve(exception.statusCode.value()) ?: throw exception
        val error = when (status) {
            HttpStatus.BAD_REQUEST -> ApplicationErrorCode.VALIDATION_FAILED
            HttpStatus.UNAUTHORIZED -> ApplicationErrorCode.UNAUTHORIZED
            HttpStatus.FORBIDDEN -> ApplicationErrorCode.FORBIDDEN
            HttpStatus.TOO_MANY_REQUESTS -> ApplicationErrorCode.TOO_MANY_REQUESTS
            HttpStatus.SERVICE_UNAVAILABLE -> ApplicationErrorCode.SERVICE_UNAVAILABLE
            HttpStatus.INTERNAL_SERVER_ERROR -> return internalError(exception)
            else -> throw exception
        }
        return statusResponse(status, error, exception.headers)
    }

    private fun statusResponse(
        status: HttpStatus,
        error: ApplicationErrorCode,
        headers: HttpHeaders = HttpHeaders.EMPTY,
    ): ResponseEntity<ErrorResponse> {
        val response = ResponseEntity.status(status).headers(headers)
        if (status == HttpStatus.UNAUTHORIZED && !headers.containsHeader(HttpHeaders.WWW_AUTHENTICATE)) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
        }
        return response.body(errorResponse(error))
    }

    private fun internalError(exception: Exception): ResponseEntity<ErrorResponse> {
        logger.error("Unexpected application error", exception)
        return ResponseEntity.internalServerError().body(
            errorResponse(ApplicationErrorCode.INTERNAL_ERROR)
        )
    }

    private fun validationFailed(
        fields: List<String>,
        error: ApplicationErrorCode = ApplicationErrorCode.VALIDATION_FAILED,
    ): ResponseEntity<ErrorResponse> {
        val details = fields.map { it.toSnakeCase() }.distinct().map { name ->
            ErrorDetail(
                code = "VALIDATION.FAILED",
                description = "Field $name is invalid",
                fieldName = name,
            )
        }
        return ResponseEntity.badRequest().body(errorResponse(error, details))
    }

    private fun errorResponse(
        error: ApplicationErrorCode,
        details: List<ErrorDetail> = emptyList(),
    ) = ErrorResponse(
        code = error.code,
        description = error.description,
        details = details,
        timestamp = OffsetDateTime.now(ZoneOffset.UTC),
    )

    private fun MethodParameter.requestName(): String? =
        getParameterAnnotation(RequestParam::class.java)?.name?.ifBlank { null }
            ?: getParameterAnnotation(PathVariable::class.java)?.name?.ifBlank { null }
            ?: getParameterAnnotation(RequestHeader::class.java)?.name?.ifBlank { null }
            ?: parameterName

    private fun String.toSnakeCase(): String =
        replace(wordBoundary, "$1_$2").lowercase()

    private companion object {
        val wordBoundary = Regex("([a-z0-9])([A-Z])")
        val logger = LoggerFactory.getLogger(ApplicationControllerAdvice::class.java)
    }
}
