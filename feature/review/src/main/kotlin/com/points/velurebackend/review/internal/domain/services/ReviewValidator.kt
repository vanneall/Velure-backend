package com.points.velurebackend.review.internal.domain.services

import com.points.velurebackend.core.api.errors.requireValidInput
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import org.springframework.stereotype.Component

@Component
internal class ReviewValidator {

    fun validate(input: ReviewInput) {
        requireValidInput(input.rating in MIN_RATING..MAX_RATING) {
            "Rating must be between $MIN_RATING and $MAX_RATING"
        }
        requireValidInput((input.comment?.trim()?.length ?: 0) <= MAX_COMMENT_LENGTH) {
            "Comment must not exceed $MAX_COMMENT_LENGTH characters"
        }
    }

    private companion object {
        const val MIN_RATING = 1
        const val MAX_RATING = 10
        const val MAX_COMMENT_LENGTH = 255
    }
}
