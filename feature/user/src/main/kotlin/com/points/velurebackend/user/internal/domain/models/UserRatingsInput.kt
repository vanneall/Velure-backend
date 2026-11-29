package com.points.velurebackend.user.internal.domain.models

import java.util.UUID

internal data class UserRatingsInput(
    val userId: UUID,
    val page: Int,
    val size: Int,
)
