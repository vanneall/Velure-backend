package com.points.velurebackend.core.api.review

import java.util.UUID

interface ReviewRegistry {

    fun findSummaries(videoIds: Collection<UUID>): Map<UUID, VideoRatingSummary>

    fun findUserReviews(userId: UUID, videoIds: Collection<UUID>): Map<UUID, UserVideoReview>
}

data class VideoRatingSummary(
    val averageRating: Double,
    val ratingsCount: Long
)

data class UserVideoReview(
    val rating: Int,
    val comment: String?
)
