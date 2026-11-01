package com.points.velurebackend.review.internal

import com.points.velurebackend.review.internal.domain.models.Review
import java.time.Instant
import java.util.UUID

internal object ReviewTestHelper {

    val reviewId: UUID = UUID.fromString("79332787-8f87-4d9c-a0d6-03001fbb4f37")
    val userId: UUID = UUID.fromString("42ccca34-d25a-443e-b778-3c37f57aec86")
    val videoId: UUID = UUID.fromString("838013cd-e942-48f9-904c-d83a97838e68")

    fun review(
        id: UUID = reviewId,
        userId: UUID = this.userId,
        videoId: UUID = this.videoId,
    ) = Review(
        id = id,
        userId = userId,
        videoId = videoId,
        rating = 5,
        comment = "Отличный фильм",
        createdAt = Instant.parse("2024-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2024-01-02T00:00:00Z"),
    )
}
