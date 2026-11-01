package com.points.velurebackend.review.internal.data.entityextensions

import com.points.velurebackend.core.api.review.UserVideoReview
import com.points.velurebackend.core.api.review.VideoRatingSummary
import com.points.velurebackend.review.internal.data.repositories.RatingSummaryProjection
import com.points.velurebackend.review.internal.data.repositories.ReviewAuthorProjection
import com.points.velurebackend.review.internal.data.entities.ReviewEntity

internal fun ReviewAuthorProjection.toAuthorName(): String =
    "$firstName $lastName".trim()

internal fun RatingSummaryProjection.toModel() =
    VideoRatingSummary(
        averageRating = averageRating,
        ratingsCount = ratingsCount,
    )

internal fun ReviewEntity.toUserVideoReview() =
    UserVideoReview(
        rating = rating.toInt(),
        comment = comment,
    )
