package com.points.velurebackend.core.api.review

import com.points.velurebackend.core.pagination.OffsetPagination
import java.net.URI
import java.time.Instant
import java.util.UUID

interface ReviewRegistry {

    fun getVideosRatingSummaries(videoIds: Collection<UUID>): Map<UUID, VideoRatingSummary>

    fun getUserReviews(userId: UUID, videoIds: Collection<UUID>): Map<UUID, UserVideoReview>

    fun getUserReviewDetails(userId: UUID, pagination: OffsetPagination): List<UserReviewDetails>

    fun getUserRatingSummary(userId: UUID): UserRatingSummary

    fun getUserRatings(userId: UUID, pagination: OffsetPagination): UserRatingsPage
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
    val filmCoverUrl: URI? = null,
)

data class UserRatingSummary(
    val averageRating: Double,
    val ratingsCount: Long,
    val distribution: List<UserRatingDistribution>,
)

data class UserRatingDistribution(
    val rating: Int,
    val count: Long,
)

data class UserRatingsPage(
    val items: List<UserRatingDetails>,
)

data class UserRatingDetails(
    val reviewId: UUID,
    val rating: Int,
    val ratedAt: Instant,
    val comment: String?,
    val video: UserRatedVideo,
)

data class UserRatedVideo(
    val id: UUID,
    val title: String,
    val previewUrl: URI?,
    val releaseYear: Int,
    val filmCoverUrl: URI? = null,
)
