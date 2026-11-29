package com.points.velurebackend.user.internal.api.extensions

import com.points.velurebackend.user.internal.api.generated.model.UpdateUserProfileRequest
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import java.util.UUID

internal fun UpdateUserProfileRequest.toInput(userId: UUID) = UpdateUserProfileInput(
    userId = userId,
    firstName = firstName,
    lastName = lastName,
    email = email,
    avatarUrl = avatarUrl?.toString(),
)
