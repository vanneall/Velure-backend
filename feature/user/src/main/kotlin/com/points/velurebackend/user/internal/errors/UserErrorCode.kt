package com.points.velurebackend.user.internal.errors

import com.points.velurebackend.core.api.errors.ErrorCode

internal enum class UserErrorCode(val description: String) : ErrorCode {
    INVALID_PROFILE("Profile validation failed"),
    EMAIL_ALREADY_EXISTS("Email is already used by another account"),
    USER_NOT_FOUND("User was not found"),
    INVALID_FIRST_NAME("First name is invalid"),
    INVALID_LAST_NAME("Last name is invalid"),
    INVALID_EMAIL("Email is invalid"),
    IMAGE_URL_TOO_LONG("Image URL is too long"),
    INVALID_IMAGE_URL("Image URL is invalid"),
    INVALID_IMAGE_HOST_OR_SCHEME("Image URL must use HTTP or HTTPS"),
    UNSUPPORTED_IMAGE_TYPE("Image must be a JPEG, PNG, or WebP file"),
    EMPTY_IMAGE("Image must be non-empty"),
    IMAGE_TOO_LARGE("Image must be no larger than 10 MB"),
    IMAGE_TYPE_MISMATCH("Image content does not match its file type"),
}
