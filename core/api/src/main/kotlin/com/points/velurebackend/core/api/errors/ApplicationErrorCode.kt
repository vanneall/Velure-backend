package com.points.velurebackend.core.api.errors

internal enum class ApplicationErrorCode(
    val description: String,
    publicCode: String? = null,
) {
    VALIDATION_FAILED("Request validation failed"),
    INVALID_BODY("Request body is invalid", "APPLICATION.VALIDATION_FAILED"),
    UNAUTHORIZED("Authentication required", "AUTH.UNAUTHORIZED"),
    FORBIDDEN("Access denied", "AUTH.FORBIDDEN"),
    TOO_MANY_REQUESTS("Too many requests. Please try again later."),
    SERVICE_UNAVAILABLE("Service temporarily unavailable"),
    INTERNAL_ERROR("Unexpected internal error");

    val code: String = publicCode ?: "${ApplicationErrorHost.name}.$name"
}
