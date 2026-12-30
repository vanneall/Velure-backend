package com.points.velurebackend.user.internal.domain.models

import com.points.velurebackend.core.pagination.OffsetPagination
import java.net.URI
import java.time.Instant
import java.util.UUID

internal data class UpdateUserProfileInput(
    val userId: UUID,
    val firstName: String,
    val lastName: String,
    val email: String,
)

internal enum class ProfileImageKind(val key: String) {
    AVATAR("avatar"),
    WALLPAPER("wallpaper")
}

internal data class UpdateProfileImageUrlInput(
    val userId: UUID,
    val imageKind: ProfileImageKind,
    val url: String?
)

internal data class UploadProfileImageInput(
    val userId: UUID,
    val imageKind: ProfileImageKind,
    val contentType: String?,
    val bytes: ByteArray
)

internal data class UserProfileReviewsInput(
    val userId: UUID,
    val pagination: OffsetPagination,
)

internal data class UserProfile(
    val id: UUID,
    val firstName: String,
    val lastName: String,
    val email: String,
    val avatarUrl: URI?,
    val wallpaperUrl: URI?,
    val createdAt: Instant,
    val updatedAt: Instant
)

internal data class UserProfileRecord(
    val id: UUID,
    val firstName: String,
    val lastName: String,
    val email: String,
    val avatarUrl: String?,
    val avatarObjectKey: String?,
    val wallpaperUrl: String?,
    val wallpaperObjectKey: String?,
    val createdAt: Instant,
    val updatedAt: Instant
)
