package com.points.velurebackend.review.internal.domain

import com.points.velurebackend.review.internal.ReviewTestHelper.userId
import com.points.velurebackend.review.internal.ReviewTestHelper.videoId
import com.points.velurebackend.review.internal.assertReviewError
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import com.points.velurebackend.review.internal.domain.services.ReviewValidator
import com.points.velurebackend.review.internal.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.errors.ReviewFieldError
import com.points.velurebackend.review.internal.errors.ReviewValidationException
import kotlin.test.Test
import kotlin.test.assertEquals

class ReviewValidatorTest {
    private val validator = ReviewValidator()
    private val input = ReviewInput(userId, videoId, rating = 5, comment = null)

    @Test
    fun `rating and trimmed comment accept inclusive limits`() {
        validator.validate(input.copy(rating = 1))
        validator.validate(input.copy(rating = 10, comment = " " + "x".repeat(255) + " "))
    }

    @Test
    fun `rating outside either limit identifies rating`() {
        for (rating in listOf(0, 11)) {
            assertField("rating", ReviewErrorCode.INVALID_RATING) {
                validator.validate(input.copy(rating = rating))
            }
        }
    }

    @Test
    fun `comment longer than 255 characters identifies comment`() {
        assertField("comment", ReviewErrorCode.COMMENT_TOO_LONG) {
            validator.validate(input.copy(comment = "x".repeat(256)))
        }
    }

    @Test
    fun `invalid rating and comment are reported together`() {
        val error = assertReviewError<ReviewValidationException>(ReviewErrorCode.VALIDATION_FAILED) {
            validator.validate(input.copy(rating = 0, comment = "x".repeat(256)))
        }
        assertEquals(
            listOf(
                ReviewFieldError("rating", ReviewErrorCode.INVALID_RATING),
                ReviewFieldError("comment", ReviewErrorCode.COMMENT_TOO_LONG),
            ),
            error.fieldErrors,
        )
    }

    private fun assertField(name: String, code: ReviewErrorCode, block: () -> Unit) {
        val error = assertReviewError<ReviewValidationException>(code, block)
        assertEquals(listOf(ReviewFieldError(name, code)), error.fieldErrors)
    }
}
