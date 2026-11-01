package com.points.velurebackend.review.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.logging.runBlockingWithLoggingContext
import com.points.velurebackend.review.internal.api.generated.ReviewApi
import com.points.velurebackend.review.internal.api.extensions.toInput
import com.points.velurebackend.review.internal.api.extensions.toResponse
import com.points.velurebackend.review.internal.api.generated.model.ReviewListQuery
import com.points.velurebackend.review.internal.api.generated.model.ReviewListResponse
import com.points.velurebackend.review.internal.api.generated.model.ReviewResponse
import com.points.velurebackend.review.internal.api.generated.model.UpsertReviewRequest
import com.points.velurebackend.review.internal.domain.services.ReviewService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
internal class ReviewController(
    private val reviews: ReviewService,
    private val currentUser: CurrentUserProvider
) : ReviewApi {

    override fun getApiV1VideosByVideoIdReviews(
        videoId: UUID,
        reviewListQuery: ReviewListQuery,
    ): ResponseEntity<ReviewListResponse> {
        val result = runBlockingWithLoggingContext(
            values = mapOf("video_id" to videoId),
        ) {
            reviews.getByVideoWithAuthors(reviewListQuery.toInput(videoId))
        }
        return ResponseEntity.ok(
            ReviewListResponse(
                items = result.reviews.map { review ->
                    review.toResponse(result.authorNames[review.userId])
                }
            )
        )
    }

    override fun putApiV1VideosByVideoIdReviews(
        videoId: UUID,
        upsertReviewRequest: UpsertReviewRequest
    ): ResponseEntity<ReviewResponse> {
        val userId = currentUser.requireId()
        val review = reviews.upsert(upsertReviewRequest.toInput(userId, videoId))
        return ResponseEntity.ok(
            review.toResponse(reviews.findAuthorNames(listOf(userId))[userId])
        )
    }

    override fun deleteApiV1VideosByVideoIdReviews(videoId: UUID): ResponseEntity<Unit> {
        reviews.remove(currentUser.requireId(), videoId)
        return ResponseEntity.noContent().build()
    }

}
