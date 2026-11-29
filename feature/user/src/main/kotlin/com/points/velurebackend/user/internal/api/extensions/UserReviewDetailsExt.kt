package com.points.velurebackend.user.internal.api.extensions

import com.points.velurebackend.core.api.review.UserReviewDetails
import com.points.velurebackend.user.internal.api.generated.model.UserProfileReviewResponse

internal fun UserReviewDetails.toResponse() = UserProfileReviewResponse(
    reviewId = reviewId,
    videoId = videoId,
    title = title,
    previewUrl = previewUrl,
    filmCoverUrl = filmCoverUrl,
    releaseYear = releaseYear,
    userRating = rating,
    comment = comment,
)
