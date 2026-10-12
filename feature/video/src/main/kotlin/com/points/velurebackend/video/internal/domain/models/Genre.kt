package com.points.velurebackend.video.internal.domain.models

import java.time.Instant
import java.util.UUID

internal data class Genre(
    val id: UUID,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant
)
