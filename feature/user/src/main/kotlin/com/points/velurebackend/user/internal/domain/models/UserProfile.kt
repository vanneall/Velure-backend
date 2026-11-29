package com.points.velurebackend.user.internal.domain.models

import java.net.URI
import java.time.Instant
import java.util.UUID

internal data class UpdateUserProfileInput(
    val userId: UUID,
    val firstName: String,
    val lastName: String,
    val email: String,
    val avatarUrl: String?,
)

internal data class UserProfileReviewsInput(
    val userId: UUID,
    val page: Int,
    val size: Int,
)

internal data class UserProfile(
    val id: UUID,
    val firstName: String,
    val lastName: String,
    val email: String,
    val avatarUrl: URI?,
    val createdAt: Instant,
    val updatedAt: Instant
)
