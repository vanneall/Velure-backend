package com.points.velurebackend.user.internal.api.extensions

import com.points.velurebackend.user.internal.api.generated.model.UserProfileResponse
import com.points.velurebackend.user.internal.domain.models.UserProfile
import java.time.ZoneOffset

internal fun UserProfile.toResponse() = UserProfileResponse(
    id = id,
    firstName = firstName,
    lastName = lastName,
    email = email,
    avatarUrl = avatarUrl,
    wallpaperUrl = wallpaperUrl,
    createdAt = createdAt.atOffset(ZoneOffset.UTC),
    updatedAt = updatedAt.atOffset(ZoneOffset.UTC),
)
