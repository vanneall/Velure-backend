package com.points.velurebackend.user.internal.data

import com.points.velurebackend.user.internal.domain.models.UserProfileRecord

internal sealed interface UserProfileUpdateResult {
    data class Updated(val profile: UserProfileRecord) : UserProfileUpdateResult
    data object UserNotFound : UserProfileUpdateResult
    data object EmailAlreadyExists : UserProfileUpdateResult
}

internal data class UserProfileImageUpdateResult(
    val profile: UserProfileRecord,
    val previousObjectKey: String?
)
