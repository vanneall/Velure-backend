package com.points.velurebackend.review.internal.domain.models

import java.util.UUID

internal data class ReviewInput(
    val userId: UUID,
    val videoId: UUID,
    val rating: Int,
    val comment: String?,
)
