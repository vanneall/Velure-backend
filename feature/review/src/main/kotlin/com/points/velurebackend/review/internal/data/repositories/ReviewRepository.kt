package com.points.velurebackend.review.internal.data.repositories

import com.points.velurebackend.review.internal.data.entities.ReviewEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.util.UUID

internal interface ReviewRepository : JpaRepository<ReviewEntity, UUID> {

    @Modifying
    @Query(
        value = """
            INSERT INTO video_reviews (id, user_id, video_id, rating, comment, created_at, updated_at)
            VALUES (:id, :userId, :videoId, :rating, :comment, :now, :now)
            ON CONFLICT (user_id, video_id) DO NOTHING
        """,
        nativeQuery = true,
    )
    fun insertIfAbsent(
        @Param("id") id: UUID,
        @Param("userId") userId: UUID,
        @Param("videoId") videoId: UUID,
        @Param("rating") rating: Short,
        @Param("comment") comment: String?,
        @Param("now") now: Instant,
    ): Int

    fun findByUserIdAndVideoId(userId: UUID, videoId: UUID): ReviewEntity?

    fun findAllByUserIdAndVideoIdIn(userId: UUID, videoIds: Collection<UUID>): List<ReviewEntity>

    @Query(
        value = """
            SELECT id AS "reviewId",
                   video_id AS "videoId",
                   rating AS "rating",
                   comment AS "comment",
                   created_at AS "ratedAt"
            FROM video_reviews
            WHERE user_id = :userId
            ORDER BY created_at DESC, id DESC
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true,
    )
    fun findUserReviewRecords(
        @Param("userId") userId: UUID,
        @Param("limit") limit: Int,
        @Param("offset") offset: Long,
    ): List<UserReviewProjection>

    @Query(
        """
            SELECT review.rating AS rating,
                   COUNT(review) AS ratingCount
            FROM ReviewEntity review
            WHERE review.userId = :userId
            GROUP BY review.rating
        """
    )
    fun findUserRatingCounts(@Param("userId") userId: UUID): List<UserRatingCountProjection>

    @Query(
        value = """
            SELECT
                id AS "userId",
                first_name AS "firstName",
                last_name AS "lastName"
            FROM users
            WHERE id = :userId
        """,
        nativeQuery = true,
    )
    fun findAuthorNameByUserId(@Param("userId") userId: UUID): ReviewAuthorProjection?

    @Query(
        value = """
            SELECT review.id AS "id",
                   review.user_id AS "userId",
                   review.video_id AS "videoId",
                   review.rating AS "rating",
                   review.comment AS "comment",
                   review.created_at AS "createdAt",
                   review.updated_at AS "updatedAt",
                   author.first_name AS "firstName",
                   author.last_name AS "lastName"
            FROM video_reviews review
            JOIN users author ON author.id = review.user_id
            WHERE review.video_id = :videoId
            ORDER BY
                CASE WHEN :sort = 'NEWEST' THEN review.created_at END DESC,
                CASE WHEN :sort = 'OLDEST' THEN review.created_at END ASC,
                CASE WHEN :sort = 'LOWEST_RATING' THEN review.rating END ASC,
                CASE WHEN :sort = 'HIGHEST_RATING' THEN review.rating END DESC,
                review.created_at DESC,
                review.id DESC
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true,
    )
    fun findReviewDetailsByVideoId(
        @Param("videoId") videoId: UUID,
        @Param("sort") sort: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Long,
    ): List<ReviewWithAuthorProjection>

    @Query(
        """
            SELECT review.rating AS rating,
                   COUNT(review) AS ratingsCount
            FROM ReviewEntity review
            WHERE review.videoId = :videoId
            GROUP BY review.rating
        """
    )
    fun findRatingCountsByVideoId(@Param("videoId") videoId: UUID): List<RatingCountProjection>

    @Modifying
    @Query("DELETE FROM ReviewEntity review WHERE review.userId = :userId AND review.videoId = :videoId")
    fun deleteByUserIdAndVideoId(
        @Param("userId") userId: UUID,
        @Param("videoId") videoId: UUID
    ): Int

    @Query(
        """
            SELECT review.videoId AS videoId,
                   AVG(review.rating) AS averageRating,
                   COUNT(review) AS ratingsCount
            FROM ReviewEntity review
            WHERE review.videoId IN :videoIds
            GROUP BY review.videoId
        """
    )
    fun findRatingSummaries(@Param("videoIds") videoIds: Collection<UUID>): List<RatingSummaryProjection>
}

