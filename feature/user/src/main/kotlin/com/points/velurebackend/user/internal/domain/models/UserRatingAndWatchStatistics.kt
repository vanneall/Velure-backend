package com.points.velurebackend.user.internal.domain.models

import com.points.velurebackend.core.api.review.UserRatingDistribution

internal data class UserRatingAndWatchStatistics(
    val averageRating: Double,
    val ratingsCount: Long,
    val distribution: List<UserRatingDistribution>,
    val completedVideosCount: Long,
    val watchedSeconds: Long,
)
