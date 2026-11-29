package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserRatingsPage
import com.points.velurebackend.core.api.watchhistory.WatchHistoryRegistry
import com.points.velurebackend.user.internal.domain.models.UserRatingAndWatchStatistics
import com.points.velurebackend.user.internal.domain.models.UserRatingsInput
import org.springframework.stereotype.Service
import java.util.UUID

@Service
internal class UserRatingStatisticsService(
    private val reviews: ReviewRegistry,
    private val watchHistory: WatchHistoryRegistry,
) {
    fun getSummary(userId: UUID): UserRatingAndWatchStatistics {
        val ratingSummary = reviews.getUserRatingSummary(userId = userId)
        val watchStatistics = watchHistory.getStatistics(userId = userId)

        return UserRatingAndWatchStatistics(
            averageRating = ratingSummary.averageRating,
            ratingsCount = ratingSummary.ratingsCount,
            distribution = ratingSummary.distribution,
            completedVideosCount = watchStatistics.completedVideosCount,
            watchedSeconds = watchStatistics.watchedSeconds,
        )
    }

    fun getRatings(input: UserRatingsInput): UserRatingsPage =
        reviews.getUserRatings(
            userId = input.userId,
            page = input.page,
            size = input.size,
        )
}
