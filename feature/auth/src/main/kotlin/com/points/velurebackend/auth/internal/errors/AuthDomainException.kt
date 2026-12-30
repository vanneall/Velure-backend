package com.points.velurebackend.auth.internal.errors

import com.points.velurebackend.core.api.errors.DomainException

internal sealed class AuthDomainException(
    errorCode: AuthErrorCode,
    message: String = errorCode.description,
    cause: Throwable? = null,
) : DomainException(message, AuthErrorHost, errorCode, cause)

internal class EmailAlreadyExistsException(cause: Throwable? = null) :
    AuthDomainException(AuthErrorCode.EMAIL_ALREADY_EXISTS, cause = cause)

internal class InvalidCredentialsException : AuthDomainException(AuthErrorCode.INVALID_CREDENTIALS)

internal class InvalidRefreshTokenException(cause: Throwable? = null) :
    AuthDomainException(AuthErrorCode.TOKEN_INVALID, cause = cause)

internal class InvalidSessionException : AuthDomainException(AuthErrorCode.UNAUTHORIZED)

internal data class AuthFieldError(
    val fieldName: String,
    val errorCode: AuthErrorCode,
    val description: String = errorCode.description,
)

internal class AuthValidationException(
    val fieldErrors: List<AuthFieldError>,
) : AuthDomainException(
    errorCode = fieldErrors.singleOrNull()?.errorCode ?: AuthErrorCode.VALIDATION_FAILED,
    message = fieldErrors.singleOrNull()?.description ?: AuthErrorCode.VALIDATION_FAILED.description,
)
