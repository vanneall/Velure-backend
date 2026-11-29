package com.points.velurebackend.review.internal.data.repositories

import com.points.velurebackend.review.internal.domain.models.UserReviewRecord

internal fun UserReviewProjection.toRecord(): UserReviewRecord = UserReviewRecord(
    reviewId = reviewId,
    videoId = videoId,
    rating = rating.toInt(),
    comment = comment,
    ratedAt = ratedAt,
)
