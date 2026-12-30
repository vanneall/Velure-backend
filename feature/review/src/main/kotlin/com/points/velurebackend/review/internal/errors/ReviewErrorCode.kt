package com.points.velurebackend.review.internal.errors

import com.points.velurebackend.core.api.errors.ErrorCode

internal enum class ReviewErrorCode(val description: String) : ErrorCode {
    VIDEO_NOT_FOUND("Video was not found"),
    ALREADY_EXISTS("Review already exists"),
    INVALID_RATING("Rating must be between 1 and 10"),
    COMMENT_TOO_LONG("Comment must not exceed 255 characters"),
    INVALID_PAGE_SIZE("Size must not exceed 100"),
    VALIDATION_FAILED("Review validation failed"),
}
