package com.points.velurebackend.review.internal.data.repositories

import java.time.Instant
import java.util.UUID

internal interface ReviewWithAuthorProjection {
    val id: UUID
    val userId: UUID
    val videoId: UUID
    val rating: Short
    val comment: String?
    val createdAt: Instant
    val updatedAt: Instant
    val firstName: String
    val lastName: String
}
