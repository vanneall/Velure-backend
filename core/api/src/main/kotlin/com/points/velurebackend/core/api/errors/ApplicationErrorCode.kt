package com.points.velurebackend.core.api.errors

internal enum class ApplicationErrorCode(
    val description: String,
    publicCode: String? = null,
) : ErrorCode {
    VALIDATION_FAILED("Request validation failed"),
    INVALID_BODY("Request body is invalid", "APPLICATION.VALIDATION_FAILED"),
    MISSING_CURRENT_USER("Authentication required", "AUTH.ILLEGAL_ARGUMENT"),
    UNAUTHORIZED("Authentication required", "AUTH.UNAUTHORIZED"),
    FORBIDDEN("Access denied", "AUTH.FORBIDDEN"),
    TOO_MANY_REQUESTS("Too many requests. Please try again later."),
    SERVICE_UNAVAILABLE("Service temporarily unavailable"),
    INTERNAL_ERROR("Unexpected internal error");

    val code: String = publicCode ?: ErrorCodeFactory.create(ApplicationErrorHost, this)
}
