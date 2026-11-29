package com.points.velurebackend.user.internal.api.extensions

import com.points.velurebackend.core.api.review.UserRatingDetails
import com.points.velurebackend.user.internal.api.generated.model.UserRatedVideoResponse
import com.points.velurebackend.user.internal.api.generated.model.UserRatingItemResponse
import java.time.ZoneOffset

internal fun UserRatingDetails.toResponse() = UserRatingItemResponse(
    reviewId = reviewId,
    userRating = rating,
    ratedAt = ratedAt.atOffset(ZoneOffset.UTC),
    comment = comment,
    video = UserRatedVideoResponse(
        id = video.id,
        title = video.title,
        previewUrl = video.previewUrl,
        filmCoverUrl = video.filmCoverUrl,
        releaseYear = video.releaseYear,
    ),
)
