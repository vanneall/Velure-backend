package com.points.velurebackend.user.internal.api.extensions

import com.points.velurebackend.user.internal.api.generated.model.UserRatingDistributionItem
import com.points.velurebackend.user.internal.api.generated.model.UserRatingSummaryResponse
import com.points.velurebackend.user.internal.domain.models.UserRatingAndWatchStatistics

internal fun UserRatingAndWatchStatistics.toResponse() = UserRatingSummaryResponse(
    averageRating = averageRating,
    ratingsCount = ratingsCount,
    completedVideosCount = completedVideosCount,
    watchedSeconds = watchedSeconds,
    distribution = distribution.map { distributionItem ->
        UserRatingDistributionItem(
            rating = distributionItem.rating,
            count = distributionItem.count,
        )
    },
)
