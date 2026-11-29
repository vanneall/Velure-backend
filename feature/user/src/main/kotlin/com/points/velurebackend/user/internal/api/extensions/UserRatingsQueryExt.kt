package com.points.velurebackend.user.internal.api.extensions

import com.points.velurebackend.user.internal.api.generated.model.UserProfileReviewsQuery
import com.points.velurebackend.user.internal.domain.models.UserRatingsInput
import java.util.UUID

internal fun UserProfileReviewsQuery.toUserRatingsInput(userId: UUID) = UserRatingsInput(
    userId = userId,
    page = page,
    size = propertySize,
)
