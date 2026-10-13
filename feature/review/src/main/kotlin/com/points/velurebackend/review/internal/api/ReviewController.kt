package com.points.velurebackend.review.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.review.internal.api.generated.ReviewApi
import com.points.velurebackend.review.internal.api.generated.model.ReviewListResponse
import com.points.velurebackend.review.internal.api.generated.model.ReviewResponse
import com.points.velurebackend.review.internal.api.generated.model.UpsertReviewRequest
import com.points.velurebackend.review.internal.data.ReviewEntity
import com.points.velurebackend.review.internal.domain.ReviewService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
internal class ReviewController(
    private val reviews: ReviewService,
    private val currentUser: CurrentUserProvider
) : ReviewApi {

    override fun getApiV1VideosByVideoIdReviews(
        videoId: UUID,
        page: Int,
        size: Int
    ): ResponseEntity<ReviewListResponse> = ResponseEntity.ok(
        ReviewListResponse(
            items = reviews.getByVideo(videoId, page, size).map { it.toResponse() }
        )
    )

    override fun putApiV1VideosByVideoIdReviews(
        videoId: UUID,
        upsertReviewRequest: UpsertReviewRequest
    ): ResponseEntity<ReviewResponse> = ResponseEntity.ok(
        reviews.upsert(
            userId = currentUser.requireId(),
            videoId = videoId,
            rating = upsertReviewRequest.rating,
            comment = upsertReviewRequest.comment
        ).toResponse()
    )

    override fun deleteApiV1VideosByVideoIdReviews(videoId: UUID): ResponseEntity<Unit> {
        reviews.remove(currentUser.requireId(), videoId)
        return ResponseEntity.noContent().build()
    }

    private fun ReviewEntity.toResponse() = ReviewResponse(
        id = id,
        videoId = videoId,
        userId = userId,
        rating = rating.toInt(),
        comment = comment,
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
        updatedAt = updatedAt.atOffset(ZoneOffset.UTC)
    )
}
