package com.points.velurebackend.review.internal.data.entityextensions

import com.points.velurebackend.review.internal.data.entities.ReviewEntity
import com.points.velurebackend.review.internal.domain.models.Review
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import java.time.Instant
import java.util.UUID

internal fun ReviewInput.toEntity(
    id: UUID,
    now: Instant,
) = ReviewEntity(
    id = id,
    userId = userId,
    videoId = videoId,
    rating = rating.toShort(),
    comment = comment,
    createdAt = now,
    updatedAt = now,
)

internal fun ReviewEntity.updateFrom(
    input: ReviewInput,
    now: Instant,
) {
    rating = input.rating.toShort()
    comment = input.comment
    updatedAt = now
}

internal fun ReviewEntity.toModel() = Review(
    id = id,
    userId = userId,
    videoId = videoId,
    rating = rating.toInt(),
    comment = comment,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
