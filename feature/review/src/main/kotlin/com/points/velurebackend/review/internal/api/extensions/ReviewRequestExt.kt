package com.points.velurebackend.review.internal.api.extensions

import com.points.velurebackend.review.internal.api.generated.model.UpsertReviewRequest
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import java.util.UUID

internal fun UpsertReviewRequest.toInput(
    userId: UUID,
    videoId: UUID,
) = ReviewInput(
    userId = userId,
    videoId = videoId,
    rating = rating,
    comment = comment,
)
