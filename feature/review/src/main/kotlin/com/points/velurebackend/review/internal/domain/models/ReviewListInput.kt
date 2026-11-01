package com.points.velurebackend.review.internal.domain.models

import java.util.UUID

internal data class ReviewListInput(
    val videoId: UUID,
    val page: Int,
    val size: Int,
)
