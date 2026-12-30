package com.points.velurebackend.auth.internal.errors

import com.points.velurebackend.core.api.errors.ErrorCode

internal enum class AuthErrorCode(val description: String) : ErrorCode {
    INVALID_FIRST_NAME("First name is invalid"),
    INVALID_LAST_NAME("Last name is invalid"),
    INVALID_EMAIL("Email is invalid"),
    PASSWORD_TOO_SHORT("Password is too short"),
    PASSWORD_UPPERCASE_REQUIRED("Password must contain an uppercase letter"),
    PASSWORD_DIGIT_REQUIRED("Password must contain a digit"),
    PASSWORDS_DO_NOT_MATCH("Passwords do not match"),
    VALIDATION_FAILED("Registration validation failed"),
    EMAIL_ALREADY_EXISTS("Email is already registered"),
    INVALID_CREDENTIALS("Invalid credentials"),
    TOKEN_INVALID("Invalid refresh token"),
    UNAUTHORIZED("Authentication required"),
}
