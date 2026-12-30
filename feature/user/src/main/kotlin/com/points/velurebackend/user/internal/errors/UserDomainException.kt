package com.points.velurebackend.user.internal.errors

import com.points.velurebackend.core.api.errors.DomainException

internal sealed class UserDomainException(
    errorCode: UserErrorCode,
    message: String = errorCode.description,
    cause: Throwable? = null,
) : DomainException(message, UserErrorHost, errorCode, cause)

internal class UserNotFoundException : UserDomainException(UserErrorCode.USER_NOT_FOUND)

internal class UserEmailAlreadyExistsException(cause: Throwable? = null) :
    UserDomainException(UserErrorCode.EMAIL_ALREADY_EXISTS, cause = cause)

internal data class UserFieldError(val fieldName: String, val errorCode: UserErrorCode)

internal class UserValidationException(val fieldErrors: List<UserFieldError>) : UserDomainException(
    UserErrorCode.INVALID_PROFILE,
    fieldErrors.singleOrNull()?.errorCode?.description ?: UserErrorCode.INVALID_PROFILE.description,
)

internal class UserImageTooLargeException(cause: Throwable? = null) : UserDomainException(
    UserErrorCode.INVALID_PROFILE,
    UserErrorCode.IMAGE_TOO_LARGE.description,
    cause,
)
