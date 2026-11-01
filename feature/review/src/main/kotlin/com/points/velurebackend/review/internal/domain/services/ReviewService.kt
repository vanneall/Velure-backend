package com.points.velurebackend.review.internal.domain.services

import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserVideoReview
import com.points.velurebackend.core.api.review.VideoRatingSummary
import com.points.velurebackend.core.db.DEFAULT_DB_BATCH_SIZE
import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.core.uuid.UuidGenerator
import com.points.velurebackend.review.internal.data.entities.ReviewEntity
import com.points.velurebackend.review.internal.data.entityextensions.toAuthorName
import com.points.velurebackend.review.internal.data.entityextensions.toEntity
import com.points.velurebackend.review.internal.data.entityextensions.toModel
import com.points.velurebackend.review.internal.data.entityextensions.toUserVideoReview
import com.points.velurebackend.review.internal.data.entityextensions.updateFrom
import com.points.velurebackend.review.internal.data.repositories.ReviewRepository
import com.points.velurebackend.review.internal.domain.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.domain.errors.ReviewException
import com.points.velurebackend.review.internal.domain.models.Review
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import com.points.velurebackend.review.internal.domain.models.ReviewListInput
import com.points.velurebackend.review.internal.domain.models.ReviewListResult
import com.points.velurebackend.video.VideoCatalog
import io.github.oshai.kotlinlogging.KLogging
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.slf4j.MDCContext
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
internal class ReviewService(
    private val repository: ReviewRepository,
    private val videos: VideoCatalog,
    private val reviewValidator: ReviewValidator,
    private val uuidGenerator: UuidGenerator,
) : ReviewRegistry {

    @Transactional
    fun upsert(input: ReviewInput): Review {
        reviewValidator.validate(input)
        val normalizedInput = input.copy(comment = input.comment?.trim()?.takeIf(String::isNotEmpty))
        requireVideo(input.videoId)
        val existingReview = repository.findByUserIdAndVideoId(input.userId, input.videoId)
        val now = Instant.now()
        val review = existingReview?.apply {
            updateFrom(
                input = normalizedInput,
                now = now,
            )
        } ?: normalizedInput.toEntity(
            id = uuidGenerator.generate(),
            now = now,
        )

        val savedReview = repository.save(review)
        logger.info {
            "Review upserted: user_id=${input.userId}, video_id=${input.videoId}, " +
                    "review_id=${savedReview.id}, created=${existingReview == null}"
        }
        return savedReview.toModel()
    }

    @Transactional(readOnly = true)
    fun getByVideo(input: ReviewListInput): List<Review> {
        return loadReviews(input)
    }

    suspend fun getByVideoWithAuthors(input: ReviewListInput): ReviewListResult = coroutineScope {
        val reviews = async(MDCContext()) {
            loadReviews(input)
        }
        val authorNames = async(MDCContext()) {
            val reviewItems = reviews.await()
            loadAuthorNames(reviewItems.map(Review::userId).toSet())
        }

        ReviewListResult(
            reviews = reviews.await(),
            authorNames = authorNames.await(),
        )
    }

    @Transactional(readOnly = true)
    fun findAuthorNames(userIds: Collection<UUID>): Map<UUID, String> {
        return loadAuthorNames(userIds)
    }

    private fun loadReviews(input: ReviewListInput): List<Review> {
        requireVideo(input.videoId)
        val reviews = repository.findAllByVideoIdOrderByCreatedAtDesc(
            videoId = input.videoId,
            pageable = PageRequest.of(
                input.page,
                input.size),
        ).content
        logger.debug {
            "Reviews listed: video_id=${input.videoId}, page=${input.page}, size=${input.size}, result_count=${reviews.size}"
        }
        return reviews.map(ReviewEntity::toModel)
    }

    private fun loadAuthorNames(userIds: Collection<UUID>): Map<UUID, String> {
        if (userIds.isEmpty()) return emptyMap()

        val authorNames = userIds
            .distinct()
            .chunked(DEFAULT_DB_BATCH_SIZE)
            .flatMap(repository::findAuthorNames)
            .associate { author -> author.userId to author.toAuthorName() }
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

        val summaries = videoIds
            .distinct()
            .chunked(DEFAULT_DB_BATCH_SIZE)
            .flatMap(repository::findRatingSummaries)
            .associate { row -> row.videoId to row.toModel() }
        logger.debug { "Review summaries loaded: videos_count=${videoIds.size}, result_count=${summaries.size}" }
        return summaries
    }

    @Transactional(readOnly = true)
    override fun findUserReviews(userId: UUID, videoIds: Collection<UUID>): Map<UUID, UserVideoReview> {
        if (videoIds.isEmpty()) return emptyMap()

        val reviews = videoIds
            .distinct()
            .chunked(DEFAULT_DB_BATCH_SIZE)
            .flatMap { videoIdsBatch -> repository.findAllByUserIdAndVideoIdIn(userId, videoIdsBatch) }
            .associate { review -> review.videoId to review.toUserVideoReview() }
        logger.debug { "User reviews loaded: user_id=$userId, videos_count=${videoIds.size}, result_count=${reviews.size}" }
        return reviews
    }

    private fun requireVideo(videoId: UUID) {
        if (!videos.exists(videoId)) {
            throw ReviewException(
                errorCode = ReviewErrorCode.VIDEO_NOT_FOUND,
                message = "Video was not found",
            )
        }
    }

    private companion object : Loggable()
}
