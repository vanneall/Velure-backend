package com.points.velurebackend.watchhistory.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserVideoReview
import com.points.velurebackend.core.api.review.VideoRatingSummary
import com.points.velurebackend.core.api.watchlater.WatchLaterRegistry
import com.points.velurebackend.watchhistory.internal.api.generated.WatchHistoryApi
import com.points.velurebackend.watchhistory.internal.api.generated.model.UpdateWatchProgressRequest
import com.points.velurebackend.watchhistory.internal.api.generated.model.WatchHistoryListResponse
import com.points.velurebackend.watchhistory.internal.api.generated.model.WatchHistoryVideoResponse
import com.points.velurebackend.watchhistory.internal.api.generated.model.WatchProgressResponse
import com.points.velurebackend.watchhistory.internal.domain.WatchHistoryItem
import com.points.velurebackend.watchhistory.internal.domain.WatchHistoryService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
internal class WatchHistoryController(
    private val history: WatchHistoryService,
    private val watchLater: WatchLaterRegistry,
    private val currentUser: CurrentUserProvider,
    private val reviews: ReviewRegistry
) : WatchHistoryApi {

    override fun getApiV1WatchHistory(
        limit: Int,
        offset: Int,
        query: String?,
        genre: String?
    ): ResponseEntity<WatchHistoryListResponse> {
        val userId = currentUser.requireId()
        val items = history.getVideos(userId, limit, offset, query, genre)
        val videoIds = items.map { it.video.id }
        val watchLaterIds = watchLater.findContainedVideoIds(userId, videoIds)
        val summaries = reviews.getVideosRatingSummaries(videoIds = videoIds)
        val userReviews = reviews.getUserReviews(userId = userId, videoIds = videoIds)
        return ResponseEntity.ok(
            WatchHistoryListResponse(
                items = items.map {
                    it.toResponse(
                        it.video.id in watchLaterIds,
                        summaries[it.video.id],
                        userReviews[it.video.id]
                    )
                }
            )
        )
    }

    override fun getApiV1WatchHistoryContinue(limit: Int, offset: Int): ResponseEntity<WatchHistoryListResponse> {
        val userId = currentUser.requireId()
        val items = history.getContinueVideos(userId, limit, offset)
        val videoIds = items.map { it.video.id }
        val watchLaterIds = watchLater.findContainedVideoIds(userId, videoIds)
        val summaries = reviews.getVideosRatingSummaries(videoIds = videoIds)
        val userReviews = reviews.getUserReviews(userId = userId, videoIds = videoIds)
        return ResponseEntity.ok(
            WatchHistoryListResponse(
                items = items.map {
                    it.toResponse(
                        it.video.id in watchLaterIds,
                        summaries[it.video.id],
                        userReviews[it.video.id]
                    )
                }
            )
        )
    }

    override fun putApiV1WatchHistoryByVideoId(
        videoId: UUID,
        updateWatchProgressRequest: UpdateWatchProgressRequest
    ): ResponseEntity<WatchProgressResponse> {
        val progress = history.update(
            currentUser.requireId(),
            videoId,
            updateWatchProgressRequest.positionSeconds
        )
        return ResponseEntity.ok(
            WatchProgressResponse(
                videoId = videoId,
                positionSeconds = progress.positionSeconds,
                completed = progress.completed,
                updatedAt = progress.updatedAt.atOffset(ZoneOffset.UTC)
            )
        )
    }

    override fun deleteApiV1WatchHistoryByVideoId(videoId: UUID): ResponseEntity<Unit> {
        history.remove(currentUser.requireId(), videoId)
        return ResponseEntity.noContent().build()
    }

    override fun deleteApiV1WatchHistory(): ResponseEntity<Unit> {
        history.clear(currentUser.requireId())
        return ResponseEntity.noContent().build()
    }

    private fun WatchHistoryItem.toResponse(
        inWatchLater: Boolean,
        summary: VideoRatingSummary?,
        userReview: UserVideoReview?
    ) = WatchHistoryVideoResponse(
        id = video.id,
        name = video.name,
        description = video.description,
        releaseYear = video.releaseYear,
        ageRating = video.ageRating,
        genres = video.genres,
        tags = video.tags,
        durationSeconds = video.durationSeconds,
        previewUrl = video.previewUrl,
        filmCoverUrl = video.filmCoverUrl,
        sizeBytes = video.sizeBytes,
        watchLater = inWatchLater,
        watchProgressSeconds = progress.positionSeconds,
        watchCompleted = progress.completed,
        watchUpdatedAt = progress.updatedAt.atOffset(ZoneOffset.UTC),
        averageRating = summary?.averageRating,
        ratingsCount = summary?.ratingsCount ?: 0,
        userRating = userReview?.rating,
        userReviewComment = userReview?.comment
    )
}
