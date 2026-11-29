package com.points.velurebackend.review.internal.domain.models

import java.util.UUID

internal data class UserReviewRecord(
    val reviewId: UUID,
    val videoId: UUID,
    val rating: Int,
    val comment: String?,
)
