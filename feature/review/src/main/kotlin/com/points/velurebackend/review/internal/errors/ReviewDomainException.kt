package com.points.velurebackend.review.internal.errors

import com.points.velurebackend.core.api.errors.DomainException

internal sealed class ReviewDomainException(
    errorCode: ReviewErrorCode,
    message: String = errorCode.description,
    cause: Throwable? = null,
) : DomainException(message, ReviewErrorHost, errorCode, cause)

internal class ReviewVideoNotFoundException(cause: Throwable? = null) :
    ReviewDomainException(ReviewErrorCode.VIDEO_NOT_FOUND, cause = cause)

internal class ReviewAlreadyExistsException(cause: Throwable? = null) :
    ReviewDomainException(ReviewErrorCode.ALREADY_EXISTS, cause = cause)

internal data class ReviewFieldError(
    val fieldName: String,
    val errorCode: ReviewErrorCode,
)

internal class ReviewValidationException(
    val fieldErrors: List<ReviewFieldError>,
) : ReviewDomainException(fieldErrors.singleOrNull()?.errorCode ?: ReviewErrorCode.VALIDATION_FAILED)
