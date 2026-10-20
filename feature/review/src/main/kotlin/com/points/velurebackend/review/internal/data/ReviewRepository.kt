package com.points.velurebackend.review.internal.data

import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

internal interface ReviewRepository : JpaRepository<ReviewEntity, UUID> {

    fun findByUserIdAndVideoId(userId: UUID, videoId: UUID): ReviewEntity?

    fun findAllByVideoIdOrderByCreatedAtDesc(videoId: UUID, pageable: Pageable): Slice<ReviewEntity>

    fun findAllByUserIdAndVideoIdIn(userId: UUID, videoIds: Collection<UUID>): List<ReviewEntity>

    @Query(
        value = """
            SELECT id AS "userId", first_name AS "firstName", last_name AS "lastName"
            FROM users
            WHERE id IN (:userIds)
        """,
        nativeQuery = true
    )
    fun findAuthorNames(@Param("userIds") userIds: Collection<UUID>): List<ReviewAuthorProjection>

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

internal interface RatingSummaryProjection {
    val videoId: UUID
    val averageRating: Double
    val ratingsCount: Long
}

internal interface ReviewAuthorProjection {
    val userId: UUID
    val firstName: String
    val lastName: String
}
