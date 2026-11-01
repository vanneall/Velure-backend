package com.points.velurebackend.review.internal.domain.models

import java.time.Instant
import java.util.UUID

internal data class Review(
    val id: UUID,
    val userId: UUID,
    val videoId: UUID,
    val rating: Int,
    val comment: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
)
