package com.points.velurebackend.review.internal.data.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Index
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "video_reviews",
    indexes = [
        Index(
            name = "idx_video_reviews_video_created_at_id",
            columnList = "video_id, created_at DESC, id DESC",
        ),
    ],
    uniqueConstraints = [
        UniqueConstraint(
            name = "uq_video_reviews_user_video",
            columnNames = ["user_id", "video_id"],
        ),
    ],
)
internal class ReviewEntity(
    @Id
    var id: UUID = UUID.randomUUID(),

    @Column(name = "user_id", nullable = false, updatable = false)
    var userId: UUID = UUID.randomUUID(),

    @Column(name = "video_id", nullable = false, updatable = false)
    var videoId: UUID = UUID.randomUUID(),

    @Column(name = "rating", nullable = false)
    var rating: Short = 1,

    @Column(name = "comment", length = 255)
    var comment: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),

)
