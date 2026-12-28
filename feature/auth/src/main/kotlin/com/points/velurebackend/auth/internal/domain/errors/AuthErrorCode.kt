package com.points.velurebackend.auth.internal.domain.errors

internal enum class AuthErrorCode {
    PASSWORDS_DO_NOT_MATCH,
    EMAIL_ALREADY_EXISTS,
    INVALID_CREDENTIALS,
    INVALID_PASSWORD,
    INVALID_REQUEST,
    ILLEGAL_ARGUMENT,
    TOKEN_INVALID,
    TOKEN_REVOKED,
    USER_NOT_FOUND
}
