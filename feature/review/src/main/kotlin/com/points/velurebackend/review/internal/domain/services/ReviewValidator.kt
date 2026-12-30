package com.points.velurebackend.review.internal.domain.services

import com.points.velurebackend.review.internal.domain.models.ReviewInput
import com.points.velurebackend.review.internal.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.errors.ReviewFieldError
import com.points.velurebackend.review.internal.errors.ReviewValidationException
import org.springframework.stereotype.Component

@Component
internal class ReviewValidator {

    fun validate(input: ReviewInput) {
        val errors = buildList {
            if (input.rating !in MIN_RATING..MAX_RATING) {
                add(ReviewFieldError("rating", ReviewErrorCode.INVALID_RATING))
            }
            if ((input.comment?.trim()?.length ?: 0) > MAX_COMMENT_LENGTH) {
                add(ReviewFieldError("comment", ReviewErrorCode.COMMENT_TOO_LONG))
            }
        }
        if (errors.isNotEmpty()) throw ReviewValidationException(errors)
    }

    fun validatePageSize(size: Int) {
        if (size > MAX_PAGE_SIZE) {
            throw ReviewValidationException(listOf(ReviewFieldError("size", ReviewErrorCode.INVALID_PAGE_SIZE)))
        }
    }

    private companion object {
        const val MIN_RATING = 1
        const val MAX_RATING = 10
        const val MAX_COMMENT_LENGTH = 255
        const val MAX_PAGE_SIZE = 100
    }
}
