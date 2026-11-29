package com.points.velurebackend.core.api.review

import java.util.UUID

interface ReviewRegistry {

    fun getVideosRatingSummaries(videoIds: Collection<UUID>): Map<UUID, VideoRatingSummary>

    fun getUserReviews(userId: UUID, videoIds: Collection<UUID>): Map<UUID, UserVideoReview>
}

data class VideoRatingSummary(
    val averageRating: Double,
    val ratingsCount: Long
)

data class UserVideoReview(
    val rating: Int,
    val comment: String?
)
