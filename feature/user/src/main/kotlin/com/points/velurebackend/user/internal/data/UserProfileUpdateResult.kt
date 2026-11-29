package com.points.velurebackend.user.internal.data

import com.points.velurebackend.user.internal.domain.models.UserProfile

internal sealed interface UserProfileUpdateResult {
    data class Updated(val profile: UserProfile) : UserProfileUpdateResult
    data object UserNotFound : UserProfileUpdateResult
    data object EmailAlreadyExists : UserProfileUpdateResult
}
