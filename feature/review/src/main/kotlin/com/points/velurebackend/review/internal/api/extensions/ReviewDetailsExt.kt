package com.points.velurebackend.review.internal.api.extensions

import com.points.velurebackend.review.internal.api.generated.model.ReviewResponse
import com.points.velurebackend.review.internal.domain.models.Review
import java.time.ZoneOffset

internal fun Review.toResponse(authorName: String?) = ReviewResponse(
    id = id,
    videoId = videoId,
    userId = userId,
    authorName = authorName,
    rating = rating,
    comment = comment,
    createdAt = createdAt.atOffset(ZoneOffset.UTC),
    updatedAt = updatedAt.atOffset(ZoneOffset.UTC),
)
