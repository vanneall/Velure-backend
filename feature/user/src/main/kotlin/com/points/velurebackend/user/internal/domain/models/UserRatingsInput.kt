package com.points.velurebackend.user.internal.domain.models

import com.points.velurebackend.core.pagination.OffsetPagination
import java.util.UUID

internal data class UserRatingsInput(
    val userId: UUID,
    val pagination: OffsetPagination,
)
