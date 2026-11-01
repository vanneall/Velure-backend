package com.points.velurebackend.review.internal.data.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "video_reviews")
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
    var updatedAt: Instant = Instant.now()
)
