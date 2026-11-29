package com.points.velurebackend.core.api.review

import java.util.UUID
import java.net.URI

interface ReviewRegistry {

    fun getVideosRatingSummaries(videoIds: Collection<UUID>): Map<UUID, VideoRatingSummary>

    fun getUserReviews(userId: UUID, videoIds: Collection<UUID>): Map<UUID, UserVideoReview>

    fun getUserReviewDetails(userId: UUID, page: Int, size: Int): List<UserReviewDetails>
}

data class VideoRatingSummary(
    val averageRating: Double,
    val ratingsCount: Long
)

data class UserVideoReview(
    val rating: Int,
    val comment: String?
)

data class UserReviewDetails(
    val reviewId: UUID,
    val videoId: UUID,
    val title: String,
    val previewUrl: URI?,
    val releaseYear: Int,
    val rating: Int,
    val comment: String?,
)
