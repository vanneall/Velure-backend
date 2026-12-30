package com.points.velurebackend.watchlater.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserVideoReview
import com.points.velurebackend.core.api.review.VideoRatingSummary
import com.points.velurebackend.core.api.watchhistory.WatchHistoryRegistry
import com.points.velurebackend.core.api.watchhistory.WatchProgress
import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.watchlater.internal.api.generated.WatchLaterApi
import com.points.velurebackend.watchlater.internal.api.generated.model.WatchLaterListResponse
import com.points.velurebackend.watchlater.internal.api.generated.model.WatchLaterVideoResponse
import com.points.velurebackend.watchlater.internal.domain.WatchLaterService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
internal class WatchLaterController(
    private val watchLater: WatchLaterService,
    private val currentUser: CurrentUserProvider,
    private val watchHistory: WatchHistoryRegistry,
    private val reviews: ReviewRegistry
) : WatchLaterApi {

    override fun getApiV1WatchLater(
        limit: Int,
        offset: Int,
        query: String?,
        genre: String?
    ): ResponseEntity<WatchLaterListResponse> {
        val userId = currentUser.requireId()
        val videos = watchLater.getVideos(userId, OffsetPagination.build(limit, offset), query, genre)
        if (videos.isEmpty()) return ResponseEntity.ok(WatchLaterListResponse(items = emptyList()))

        val videoIds = videos.map(VideoCatalogItem::id)
        val progress = watchHistory.findProgress(userId, videoIds)
        val summaries = reviews.getVideosRatingSummaries(videoIds = videoIds)
        val userReviews = reviews.getUserReviews(userId = userId, videoIds = videoIds)
        return ResponseEntity.ok(
            WatchLaterListResponse(
                items = videos.map {
                    it.toResponse(progress[it.id], summaries[it.id], userReviews[it.id])
                }
            )
        )
    }

    override fun putApiV1WatchLaterByVideoId(videoId: UUID): ResponseEntity<Unit> {
        watchLater.add(currentUser.requireId(), videoId)
        return ResponseEntity.noContent().build()
    }

    override fun deleteApiV1WatchLaterByVideoId(videoId: UUID): ResponseEntity<Unit> {
        watchLater.remove(currentUser.requireId(), videoId)
        return ResponseEntity.noContent().build()
    }

    override fun deleteApiV1WatchLater(): ResponseEntity<Unit> {
        watchLater.clear(currentUser.requireId())
        return ResponseEntity.noContent().build()
    }

    private fun VideoCatalogItem.toResponse(
        progress: WatchProgress?,
        summary: VideoRatingSummary?,
        userReview: UserVideoReview?
    ) = WatchLaterVideoResponse(
        id = id,
        name = name,
        description = description,
        releaseYear = releaseYear,
        ageRating = ageRating,
        genres = genres,
        tags = tags,
        durationSeconds = durationSeconds,
        previewUrl = previewUrl,
        filmCoverUrl = filmCoverUrl,
        sizeBytes = sizeBytes,
        watchLater = true,
        watchProgressSeconds = progress?.positionSeconds,
        watchCompleted = progress?.completed ?: false,
        watchUpdatedAt = progress?.updatedAt?.atOffset(java.time.ZoneOffset.UTC),
        averageRating = summary?.averageRating,
        ratingsCount = summary?.ratingsCount ?: 0,
        userRating = userReview?.rating,
        userReviewComment = userReview?.comment
    )
}
