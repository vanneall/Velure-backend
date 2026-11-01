package com.points.velurebackend.review.internal.domain.models

import java.util.UUID

internal data class ReviewListResult(
    val reviews: List<Review>,
    val authorNames: Map<UUID, String>,
)
