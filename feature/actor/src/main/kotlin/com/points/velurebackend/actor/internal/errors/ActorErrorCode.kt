package com.points.velurebackend.actor.internal.errors

import com.points.velurebackend.core.api.errors.ErrorCode

internal enum class ActorErrorCode(val description: String) : ErrorCode {
    NOT_FOUND("Actor was not found"),
    VIDEO_NOT_FOUND("Video was not found"),
    VALIDATION_FAILED("Actor validation failed"),
    INVALID_FULL_NAME("Full name is invalid"),
    INVALID_BIRTH_COUNTRY("Birth country is invalid"),
    INVALID_BIRTH_CITY("Birth city requires a valid country"),
    BIOGRAPHY_TOO_LONG("Biography is too long"),
    INVALID_BIRTH_DATE("Birth date is invalid"),
    INVALID_FILMOGRAPHY_START_YEAR("Filmography start year is invalid"),
    INVALID_FILMOGRAPHY_END_YEAR("Filmography end year is invalid"),
    INVALID_FILMOGRAPHY_YEARS("Filmography years are invalid"),
    INVALID_AVATAR_URL("Avatar URL is invalid"),
    INVALID_BIRTH_DATE_RANGE("Birth date range is invalid"),
    INVALID_PAGINATION("Page must be non-negative and size must be between 1 and 100"),
    QUERY_TOO_LONG("Search query is too long"),
}
