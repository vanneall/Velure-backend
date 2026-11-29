package com.points.velurebackend.review.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.logging.handle
import com.points.velurebackend.core.logging.runBlockingWithLoggingContext
import com.points.velurebackend.review.internal.api.generated.ReviewApi
import com.points.velurebackend.review.internal.api.extensions.toInput
import com.points.velurebackend.review.internal.api.generated.model.ReviewListQuery
import com.points.velurebackend.review.internal.api.generated.model.ReviewListResponse
import com.points.velurebackend.review.internal.api.generated.model.ReviewResponse
import com.points.velurebackend.review.internal.api.generated.model.RatingDistributionResponse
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
    ): ResponseEntity<ReviewListResponse> = runBlockingWithLoggingContext(
        values = mapOf("video_id" to videoId),
    ) {
        handle(
            map = { reviewListQuery.toInput(videoId = videoId) },
            process = { input -> reviews.getReviews(input = input) },
            respond = { response -> ResponseEntity.ok(response) },
        )
    }

    override fun getApiV1VideosByVideoIdReviewsDistribution(
        videoId: UUID,
    ): ResponseEntity<RatingDistributionResponse> = runBlockingWithLoggingContext(
        values = mapOf("video_id" to videoId),
    ) {
        handle(
            process = { reviews.getRatingDistribution(videoId = videoId) },
            respond = { response -> ResponseEntity.ok(response) },
        )
    }

    override fun putApiV1VideosByVideoIdReviews(
        videoId: UUID,
        upsertReviewRequest: UpsertReviewRequest
    ): ResponseEntity<ReviewResponse> = runBlockingWithLoggingContext(
        values = mapOf("video_id" to videoId),
    ) {
        handle(
            map = {
                upsertReviewRequest.toInput(
                    userId = currentUser.requireId(),
                    videoId = videoId,
                )
            },
            process = { input -> reviews.upsertWithAuthor(input = input) },
            respond = { response -> ResponseEntity.ok(response) },
        )
    }

    override fun deleteApiV1VideosByVideoIdReviews(videoId: UUID): ResponseEntity<Unit> =
        runBlockingWithLoggingContext(
            values = mapOf("video_id" to videoId),
        ) {
            handle(
                map = { currentUser.requireId() to videoId },
                process = { (userId, requestedVideoId) ->
                    reviews.remove(userId = userId, videoId = requestedVideoId)
                },
                respond = { ResponseEntity.noContent().build() },
            )
        }
    }
