package com.points.velurebackend.review.internal.data.repositories

import com.points.velurebackend.core.api.review.UserVideoReview
import com.points.velurebackend.core.api.review.VideoRatingSummary
import com.points.velurebackend.core.db.DEFAULT_DB_BATCH_SIZE
import com.points.velurebackend.core.uuid.UuidGenerator
import com.points.velurebackend.review.internal.data.entities.ReviewEntity
import com.points.velurebackend.review.internal.data.entityextensions.toAuthorName
import com.points.velurebackend.review.internal.data.entityextensions.toEntity
import com.points.velurebackend.review.internal.data.entityextensions.toModel
import com.points.velurebackend.review.internal.data.entityextensions.toUserVideoReview
import com.points.velurebackend.review.internal.data.entityextensions.updateFrom
import com.points.velurebackend.review.internal.domain.models.Review
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import com.points.velurebackend.review.internal.domain.models.ReviewListInput
import com.points.velurebackend.review.internal.domain.models.ReviewWithAuthor
import com.points.velurebackend.review.internal.domain.models.UserReviewRecord
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
internal class ReviewDatasource(
    private val repository: ReviewRepository,
    private val uuidGenerator: UuidGenerator,
    private val entityManager: EntityManager,
) {

    @Transactional
    fun upsert(input: ReviewInput): Review {
        val existingReview = repository.findByUserIdAndVideoId(input.userId, input.videoId)
        val now = Instant.now()

        return if (existingReview == null) {
            insert(input = input, now = now)
        } else {
            update(existingReview = existingReview, input = input, now = now)
        }
    }

    @Transactional(readOnly = true)
    fun getReviewsByVideo(input: ReviewListInput): List<ReviewWithAuthor> =
        repository.findReviewDetailsByVideoId(
            videoId = input.videoId,
            sort = input.sort.name,
            limit = input.size,
            offset = input.page.toLong() * input.size,
        ).map(ReviewWithAuthorProjection::toModel)

    @Transactional(readOnly = true)
    fun findAuthorName(userId: UUID): String? =
        repository.findAuthorNameByUserId(userId = userId)?.toAuthorName()

    @Transactional
    fun remove(userId: UUID, videoId: UUID): Int =
        repository.deleteByUserIdAndVideoId(userId = userId, videoId = videoId)

    @Transactional(readOnly = true)
    fun getVideosRatingSummaries(videoIds: Collection<UUID>): Map<UUID, VideoRatingSummary> {
        if (videoIds.isEmpty()) return emptyMap()

        return videoIds
            .distinct()
            .chunked(DEFAULT_DB_BATCH_SIZE)
            .flatMap(repository::findRatingSummaries)
            .associate { summary -> summary.videoId to summary.toModel() }
    }

    @Transactional(readOnly = true)
    fun getUserReviews(userId: UUID, videoIds: Collection<UUID>): Map<UUID, UserVideoReview> {
        if (videoIds.isEmpty()) return emptyMap()

        return videoIds
            .distinct()
            .chunked(DEFAULT_DB_BATCH_SIZE)
            .flatMap { videoIdsBatch -> repository.findAllByUserIdAndVideoIdIn(userId, videoIdsBatch) }
            .associate { review -> review.videoId to review.toUserVideoReview() }
    }

    @Transactional(readOnly = true)
    fun getUserReviewRecords(userId: UUID, page: Int, size: Int): List<UserReviewRecord> =
        repository.findUserReviewRecords(
            userId = userId,
            limit = size,
            offset = page.toLong() * size,
        ).map(UserReviewProjection::toRecord)

    @Transactional(readOnly = true)
    fun getUserRatingCounts(userId: UUID): Map<Int, Long> =
        repository.findUserRatingCounts(userId = userId)
            .associate { ratingCount -> ratingCount.rating.toInt() to ratingCount.ratingCount }

    @Transactional(readOnly = true)
    fun getRatingCounts(videoId: UUID): Map<Int, Long> =
        repository.findRatingCountsByVideoId(videoId = videoId)
            .associate { ratingCount -> ratingCount.rating.toInt() to ratingCount.ratingsCount }

    private fun insert(input: ReviewInput, now: Instant): Review {
        val review = input.toEntity(id = uuidGenerator.generate(), now = now)
        entityManager.persist(review)
        return review.toModel()
    }

    private fun update(existingReview: ReviewEntity, input: ReviewInput, now: Instant): Review =
        existingReview
            .apply { updateFrom(input = input, now = now) }
            .toModel()
}

private fun ReviewWithAuthorProjection.toModel(): ReviewWithAuthor = ReviewWithAuthor(
    review = Review(
        id = id,
        userId = userId,
        videoId = videoId,
        rating = rating.toInt(),
        comment = comment,
        createdAt = createdAt,
        updatedAt = updatedAt,
    ),
    authorName = "$firstName $lastName".trim(),
)
