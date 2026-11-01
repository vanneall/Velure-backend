package com.points.velurebackend.review.internal.domain

import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserVideoReview
import com.points.velurebackend.core.api.review.VideoRatingSummary
import com.points.velurebackend.review.internal.data.ReviewEntity
import com.points.velurebackend.review.internal.data.ReviewRepository
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.core.logging.Loggable
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
internal class ReviewService(
    private val repository: ReviewRepository,
    private val videos: VideoCatalog
) : ReviewRegistry, Loggable() {


    @Transactional
    fun upsert(userId: UUID, videoId: UUID, rating: Int, comment: String?): ReviewEntity {
        validateRating(rating)
        val normalizedComment = normalizeComment(comment)
        requireVideo(videoId)

        val now = Instant.now()
        val existingReview = repository.findByUserIdAndVideoId(userId, videoId)
        val review = existingReview?.apply {
            this.rating = rating.toShort()
            this.comment = normalizedComment
            updatedAt = now
        } ?: ReviewEntity(
            id = UUID.randomUUID(),
            userId = userId,
            videoId = videoId,
            rating = rating.toShort(),
            comment = normalizedComment,
            createdAt = now,
            updatedAt = now
        )

        val savedReview = repository.save(review)
        logger.info {
            "Review upserted: user_id=$userId, video_id=$videoId, " +
                "review_id=${savedReview.id}, created=${existingReview == null}"
        }
        return savedReview
    }

    @Transactional(readOnly = true)
    fun getByVideo(videoId: UUID, page: Int, size: Int): List<ReviewEntity> {
        validatePage(page, size)
        requireVideo(videoId)
        val reviews = repository.findAllByVideoIdOrderByCreatedAtDesc(videoId, PageRequest.of(page, size)).content
        logger.debug { "Reviews listed: video_id=$videoId, page=$page, size=$size, result_count=${reviews.size}" }
        return reviews
    }

    @Transactional(readOnly = true)
    fun findAuthorNames(userIds: Collection<UUID>): Map<UUID, String> {
        if (userIds.isEmpty()) return emptyMap()

        val authorNames = repository.findAuthorNames(userIds).associate { author ->
            author.userId to "${author.firstName} ${author.lastName}".trim()
        }
        logger.debug { "Review authors loaded: requested_count=${userIds.size}, result_count=${authorNames.size}" }
        return authorNames
    }

    @Transactional
    fun remove(userId: UUID, videoId: UUID) {
        val deletedCount = repository.deleteByUserIdAndVideoId(userId, videoId)
        logger.info { "Review removed: user_id=$userId, video_id=$videoId, deleted_count=$deletedCount" }
    }

    @Transactional(readOnly = true)
    override fun findSummaries(videoIds: Collection<UUID>): Map<UUID, VideoRatingSummary> {
        if (videoIds.isEmpty()) return emptyMap()

        val summaries = repository.findRatingSummaries(videoIds).associate { row ->
            row.videoId to VideoRatingSummary(row.averageRating, row.ratingsCount)
        }
        logger.debug { "Review summaries loaded: videos_count=${videoIds.size}, result_count=${summaries.size}" }
        return summaries
    }

    @Transactional(readOnly = true)
    override fun findUserReviews(userId: UUID, videoIds: Collection<UUID>): Map<UUID, UserVideoReview> {
        if (videoIds.isEmpty()) return emptyMap()

        val reviews = repository.findAllByUserIdAndVideoIdIn(userId, videoIds).associate { review ->
            review.videoId to UserVideoReview(review.rating.toInt(), review.comment)
        }
        logger.debug { "User reviews loaded: user_id=$userId, videos_count=${videoIds.size}, result_count=${reviews.size}" }
        return reviews
    }

    private fun validateRating(rating: Int) {
        if (rating !in MIN_RATING..MAX_RATING) invalid("Rating must be between $MIN_RATING and $MAX_RATING")
    }

    private fun normalizeComment(comment: String?): String? {
        val normalized = comment?.trim()?.takeIf(String::isNotEmpty)
        if (normalized != null && normalized.length > MAX_COMMENT_LENGTH) {
            invalid("Comment must not exceed $MAX_COMMENT_LENGTH characters")
        }
        return normalized
    }

    private fun validatePage(page: Int, size: Int) {
        if (page < 0 || size !in 1..MAX_PAGE_SIZE) {
            invalid("Page must be non-negative and size must be between 1 and $MAX_PAGE_SIZE")
        }
    }

    private fun requireVideo(videoId: UUID) {
        if (!videos.exists(videoId)) {
            throw ReviewException(ReviewErrorCode.VIDEO_NOT_FOUND, "Video was not found")
        }
    }

    private fun invalid(message: String): Nothing =
        throw ReviewException(ReviewErrorCode.INVALID_REQUEST, message)

    private companion object {
        const val MIN_RATING = 1
        const val MAX_RATING = 5
        const val MAX_COMMENT_LENGTH = 255
        const val MAX_PAGE_SIZE = 100
    }
}
