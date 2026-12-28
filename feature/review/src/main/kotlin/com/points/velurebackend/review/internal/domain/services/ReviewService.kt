package com.points.velurebackend.review.internal.domain.services

import com.points.velurebackend.core.api.errors.requireValidInput
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserReviewDetails
import com.points.velurebackend.core.api.review.UserRatingDetails
import com.points.velurebackend.core.api.review.UserRatingDistribution
import com.points.velurebackend.core.api.review.UserRatingSummary
import com.points.velurebackend.core.api.review.UserRatedVideo
import com.points.velurebackend.core.api.review.UserRatingsPage
import com.points.velurebackend.core.api.review.UserVideoReview
import com.points.velurebackend.core.api.review.VideoRatingSummary
import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.review.internal.api.extensions.toResponse
import com.points.velurebackend.review.internal.api.generated.model.ReviewListResponse
import com.points.velurebackend.review.internal.api.generated.model.ReviewResponse
import com.points.velurebackend.review.internal.api.generated.model.RatingDistributionItem
import com.points.velurebackend.review.internal.api.generated.model.RatingDistributionResponse
import com.points.velurebackend.review.internal.data.repositories.ReviewDatasource
import com.points.velurebackend.review.internal.domain.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.domain.errors.ReviewException
import com.points.velurebackend.review.internal.domain.models.Review
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import com.points.velurebackend.review.internal.domain.models.ReviewListInput
import com.points.velurebackend.video.VideoCatalog
import org.springframework.stereotype.Service
import java.util.UUID

@Service
internal class ReviewService(
    private val datasource: ReviewDatasource,
    private val videos: VideoCatalog,
    private val reviewValidator: ReviewValidator,
) : ReviewRegistry {

    fun upsertWithAuthor(input: ReviewInput): ReviewResponse {
        val savedReview = upsert(input = input)
        val authorName = datasource.findAuthorName(userId = savedReview.userId)
        return savedReview.toResponse(authorName)
    }

    private fun upsert(input: ReviewInput): Review {
        reviewValidator.validate(input)
        requireVideo(input.videoId)
        val normalizedInput = input.copy(
            comment = input.comment?.trim()?.takeIf(String::isNotEmpty)
        )

        return datasource.upsert(input = normalizedInput)
            .also { review ->
                logger.info {
                    "Review upserted: user_id=${review.userId}, video_id=${review.videoId}, review_id=${review.id}"
                }
            }
    }

    fun getReviews(input: ReviewListInput): ReviewListResponse {
        requireVideo(input.videoId)
        val reviews = datasource.getReviewsByVideo(input = input)
        logger.debug {
            "Reviews listed: video_id=${input.videoId}, page=${input.page}, size=${input.size}, " +
                    "result_count=${reviews.size}"
        }

        return ReviewListResponse(
            items = reviews.map { reviewWithAuthor ->
                reviewWithAuthor.review.toResponse(authorName = reviewWithAuthor.authorName)
            },
        )
    }

    fun getRatingDistribution(videoId: UUID): RatingDistributionResponse {
        requireVideo(videoId)
        val ratingsCountByValue = datasource.getRatingCounts(videoId = videoId)
        val ratingsCount = ratingsCountByValue.values.sum()

        return RatingDistributionResponse(
            ratingsCount = ratingsCount,
            items = (MIN_RATING..MAX_RATING).map { rating ->
                val ratingCount = ratingsCountByValue[rating] ?: 0L
                RatingDistributionItem(
                    rating = rating,
                    share = if (ratingsCount == 0L) 0.0 else ratingCount.toDouble() / ratingsCount,
                )
            },
        )
    }

    fun remove(userId: UUID, videoId: UUID) {
        val deletedCount = datasource.remove(userId = userId, videoId = videoId)
        logger.info { "Review removed: user_id=$userId, video_id=$videoId, deleted_count=$deletedCount" }
    }

    override fun getVideosRatingSummaries(videoIds: Collection<UUID>): Map<UUID, VideoRatingSummary> =
        datasource.getVideosRatingSummaries(videoIds = videoIds).also { summaries ->
            logger.debug {
                "Review summaries loaded: videos_count=${videoIds.size}, result_count=${summaries.size}"
            }
        }

    override fun getUserReviews(userId: UUID, videoIds: Collection<UUID>): Map<UUID, UserVideoReview> =
        datasource.getUserReviews(userId = userId, videoIds = videoIds).also { reviews ->
            logger.debug {
                "User reviews loaded: user_id=$userId, videos_count=${videoIds.size}, result_count=${reviews.size}"
            }
        }

    override fun getUserReviewDetails(userId: UUID, page: Int, size: Int): List<UserReviewDetails> {
        requireValidInput(page >= 0 && size in MIN_REVIEW_PAGE_SIZE..MAX_REVIEW_PAGE_SIZE) {
            "Page must be non-negative and size must be between $MIN_REVIEW_PAGE_SIZE and $MAX_REVIEW_PAGE_SIZE"
        }

        val reviewRecords = datasource.getUserReviewRecords(userId = userId, page = page, size = size)
        val videosById = videos
            .findByIds(reviewRecords.map { review -> review.videoId })
            .associateBy { video -> video.id }
        val items = reviewRecords.mapNotNull { review ->
            val video = videosById[review.videoId] ?: return@mapNotNull null
            UserReviewDetails(
                reviewId = review.reviewId,
                videoId = video.id,
                title = video.name,
                previewUrl = video.previewUrl,
                filmCoverUrl = video.filmCoverUrl,
                releaseYear = video.releaseYear,
                rating = review.rating,
                comment = review.comment,
            )
        }

        logger.debug {
            "User review details loaded: user_id=$userId, page=$page, size=$size, result_count=${items.size}"
        }
        return items
    }

    override fun getUserRatingSummary(userId: UUID): UserRatingSummary {
        val ratingCounts = datasource.getUserRatingCounts(userId = userId)
        val ratingsCount = ratingCounts.values.sum()
        val totalRating = ratingCounts.entries.sumOf { (rating, count) -> rating * count }

        return UserRatingSummary(
            averageRating = if (ratingsCount == 0L) 0.0 else totalRating.toDouble() / ratingsCount,
            ratingsCount = ratingsCount,
            distribution = (MIN_RATING..MAX_RATING).map { rating ->
                UserRatingDistribution(rating = rating, count = ratingCounts[rating] ?: 0L)
            },
        )
    }

    override fun getUserRatings(userId: UUID, page: Int, size: Int): UserRatingsPage {
        requireValidInput(page >= 0 && size in MIN_REVIEW_PAGE_SIZE..MAX_REVIEW_PAGE_SIZE) {
            "Page must be non-negative and size must be between $MIN_REVIEW_PAGE_SIZE and $MAX_REVIEW_PAGE_SIZE"
        }

        val records = datasource.getUserReviewRecords(userId = userId, page = page, size = size)
        val videosById = if (records.isEmpty()) {
            emptyMap()
        } else {
            videos.findByIds(records.map { review -> review.videoId })
                .associateBy { video -> video.id }
        }
        val items = records.mapNotNull { review ->
            val video = videosById[review.videoId] ?: return@mapNotNull null
            UserRatingDetails(
                reviewId = review.reviewId,
                rating = review.rating,
                ratedAt = review.ratedAt,
                comment = review.comment,
                video = UserRatedVideo(
                    id = video.id,
                    title = video.name,
                    previewUrl = video.previewUrl,
                    filmCoverUrl = video.filmCoverUrl,
                    releaseYear = video.releaseYear,
                ),
            )
        }

        logger.debug {
            "User ratings loaded: user_id=$userId, page=$page, size=$size, result_count=${items.size}"
        }
        return UserRatingsPage(items = items)
    }

    private fun requireVideo(videoId: UUID) {
        if (!videos.exists(videoId)) {
            throw ReviewException(ReviewErrorCode.VIDEO_NOT_FOUND, "Video was not found")
        }
    }

    private companion object : Loggable() {
        const val MIN_RATING = 1
        const val MAX_RATING = 10
        const val MIN_REVIEW_PAGE_SIZE = 1
        const val MAX_REVIEW_PAGE_SIZE = 100
    }
}
