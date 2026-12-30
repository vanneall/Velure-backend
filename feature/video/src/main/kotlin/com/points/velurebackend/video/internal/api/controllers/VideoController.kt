package com.points.velurebackend.video.internal.api.controllers

import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.api.actor.ActorRegistry
import com.points.velurebackend.core.api.actor.ActorSummary
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserVideoReview
import com.points.velurebackend.core.api.review.VideoRatingSummary
import com.points.velurebackend.core.api.watchhistory.WatchHistoryRegistry
import com.points.velurebackend.core.api.watchhistory.WatchProgress
import com.points.velurebackend.core.api.watchlater.WatchLaterRegistry
import com.points.velurebackend.video.internal.api.generated.VideoApi
import com.points.velurebackend.video.internal.api.generated.model.CompleteVideoUploadRequest
import com.points.velurebackend.video.internal.api.generated.model.CreateVideoUploadRequest
import com.points.velurebackend.video.internal.api.generated.model.CreateVideoUploadResponse
import com.points.velurebackend.video.internal.api.generated.model.PlaybackUrlResponse
import com.points.velurebackend.video.internal.api.generated.model.PlaybackType
import com.points.velurebackend.video.internal.api.generated.model.UploadPartUrlResponse
import com.points.velurebackend.video.internal.api.generated.model.UpdateVideoMetadataRequest
import com.points.velurebackend.video.internal.api.generated.model.VideoListItemResponse
import com.points.velurebackend.video.internal.api.generated.model.VideoListResponse
import com.points.velurebackend.video.internal.api.generated.model.VideoActorResponse
import com.points.velurebackend.video.internal.api.generated.model.VideoResponse
import com.points.velurebackend.video.internal.api.generated.model.VideoStatus
import com.points.velurebackend.video.internal.api.generated.model.TeaserListResponse
import com.points.velurebackend.video.internal.api.generated.model.TeaserListItemResponse
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoPlayback
import com.points.velurebackend.video.internal.domain.models.VideoPurpose
import com.points.velurebackend.video.internal.domain.services.VideoService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
internal class VideoController(
    private val videoService: VideoService,
    private val currentUser: CurrentUserProvider,
    private val watchLater: WatchLaterRegistry,
    private val watchHistory: WatchHistoryRegistry,
    private val reviews: ReviewRegistry,
    private val actors: ActorRegistry
) : VideoApi {

    override fun getApiV1Videos(
        limit: Int,
        offset: Int,
        query: String?,
        genre: String?,
        genres: List<String>?,
        ratings: List<Int>?,
        minRating: Int?,
        yearFrom: Int?,
        yearTo: Int?
    ): ResponseEntity<VideoListResponse> {
        val videos = videoService.getVideos(
            pagination = OffsetPagination.build(limit, offset),
            query = query,
            genre = genre,
            genres = genres.orEmpty(),
            ratings = ratings.orEmpty(),
            minRating = minRating,
            yearFrom = yearFrom,
            yearTo = yearTo,
        )
        val watchLaterIds = watchLaterVideoIds(videos.map(Video::id))
        val watchProgress = watchProgress(videos.map(Video::id))
        val ratingSummaries = ratingSummaries(videos.map(Video::id))
        val userReviews = userReviews(videos.map(Video::id))
        val videoActors = actorSummaries(videos.map(Video::id))
        return ResponseEntity.ok(
            VideoListResponse(
                items = videos.map {
                    it.toListItemResponse(
                        it.id in watchLaterIds,
                        watchProgress[it.id],
                        ratingSummaries[it.id],
                        userReviews[it.id],
                        videoActors[it.id].orEmpty()
                    )
                }
            )
        )
    }

    override fun getApiV1VideosNew(limit: Int, offset: Int): ResponseEntity<VideoListResponse> {
        val videos = videoService.getNewestVideos(OffsetPagination.build(limit, offset))
        val watchLaterIds = watchLaterVideoIds(videos.map(Video::id))
        val watchProgress = watchProgress(videos.map(Video::id))
        val ratingSummaries = ratingSummaries(videos.map(Video::id))
        val userReviews = userReviews(videos.map(Video::id))
        val videoActors = actorSummaries(videos.map(Video::id))
        return ResponseEntity.ok(
            VideoListResponse(
                items = videos.map {
                    it.toListItemResponse(
                        it.id in watchLaterIds,
                        watchProgress[it.id],
                        ratingSummaries[it.id],
                        userReviews[it.id],
                        videoActors[it.id].orEmpty()
                    )
                }
            )
        )
    }

    override fun getApiV1VideosTeasers(limit: Int, offset: Int): ResponseEntity<TeaserListResponse> = ResponseEntity.ok(
        TeaserListResponse(
            items = videoService.getRecentTeasers(OffsetPagination.build(limit, offset)).map { teaser ->
                TeaserListItemResponse(
                    filmId = teaser.filmId,
                    sourceType = if (teaser.teaserVideoId != null) TeaserListItemResponse.SourceType.S3 else TeaserListItemResponse.SourceType.YOUTUBE,
                    title = teaser.title,
                    teaserVideoId = teaser.teaserVideoId,
                    youtubeVideoId = teaser.youtubeVideoId
                )
            }
        )
    )

    override fun postApiV1VideosUploads(
        createVideoUploadRequest: CreateVideoUploadRequest
    ): ResponseEntity<CreateVideoUploadResponse> {
        val upload = videoService.createUpload(
            originalName = createVideoUploadRequest.originalName,
            contentType = createVideoUploadRequest.contentType.value,
            sizeBytes = createVideoUploadRequest.sizeBytes,
            title = createVideoUploadRequest.title
                ?: createVideoUploadRequest.originalName.substringBeforeLast('.'),
            description = createVideoUploadRequest.description.orEmpty(),
            releaseYear = createVideoUploadRequest.releaseYear ?: java.time.Year.now().value,
            ageRating = createVideoUploadRequest.ageRating ?: 0,
            genres = createVideoUploadRequest.genres.orEmpty(),
            tags = createVideoUploadRequest.tags.orEmpty(),
            filmCoverUrl = createVideoUploadRequest.filmCoverUrl?.toString(),
            purpose = VideoPurpose.valueOf(createVideoUploadRequest.purpose?.name ?: "FILM"),
            teaserVideoId = createVideoUploadRequest.teaserVideoId,
            teaserYoutubeUrl = createVideoUploadRequest.teaserYoutubeUrl?.toString()
        )

        return ResponseEntity.status(HttpStatus.CREATED).body(
            CreateVideoUploadResponse(
                videoId = upload.video.id,
                status = upload.video.status.toApiStatus(),
                partSizeBytes = upload.partSizeBytes
            )
        )
    }

    override fun postApiV1VideosByVideoIdUploadsPartsByPartNumber(
        videoId: UUID,
        partNumber: Int
    ): ResponseEntity<UploadPartUrlResponse> {
        val presignedUrl = videoService.createUploadPartUrl(videoId, partNumber)

        return ResponseEntity.ok(
            UploadPartUrlResponse(
                uploadUrl = presignedUrl.url,
                expiresAt = presignedUrl.expiresAt.atOffset(ZoneOffset.UTC)
            )
        )
    }

    override fun postApiV1VideosByVideoIdUploadsComplete(
        videoId: UUID,
        completeVideoUploadRequest: CompleteVideoUploadRequest
    ): ResponseEntity<VideoResponse> {
        val parts = completeVideoUploadRequest.parts.map { part ->
            CompletedUploadPart(
                partNumber = part.partNumber,
                etag = part.etag
            )
        }
        val video = videoService.completeUpload(videoId, parts)

        return ResponseEntity.ok(video.toResponse(
            isWatchLater(video.id),
            watchProgress(video.id),
            ratingSummary(video.id),
            userReview(video.id),
            actorSummaries(video.id)
        ))
    }

    override fun deleteApiV1VideosByVideoIdUploads(videoId: UUID): ResponseEntity<Unit> {
        videoService.abortUpload(videoId)
        return ResponseEntity.noContent().build()
    }

    override fun getApiV1VideosByVideoId(videoId: UUID): ResponseEntity<VideoResponse> =
        ResponseEntity.ok(
            videoService.getVideo(videoId).toResponse(
                isWatchLater(videoId),
                watchProgress(videoId),
                ratingSummary(videoId),
                userReview(videoId),
                actorSummaries(videoId)
            )
        )

    override fun deleteApiV1VideosByVideoId(videoId: UUID): ResponseEntity<Unit> {
        videoService.deleteVideo(videoId)
        return ResponseEntity.noContent().build()
    }

    override fun putApiV1VideosByVideoIdMetadata(
        videoId: UUID,
        updateVideoMetadataRequest: UpdateVideoMetadataRequest
    ): ResponseEntity<VideoResponse> = ResponseEntity.ok(
        videoService.updateMetadata(
            videoId = videoId,
            title = updateVideoMetadataRequest.title,
            description = updateVideoMetadataRequest.description,
            releaseYear = updateVideoMetadataRequest.releaseYear,
            ageRating = updateVideoMetadataRequest.ageRating,
            genres = updateVideoMetadataRequest.genres,
            tags = updateVideoMetadataRequest.tags,
            filmCoverUrl = updateVideoMetadataRequest.filmCoverUrl?.toString(),
            teaserVideoId = updateVideoMetadataRequest.teaserVideoId,
            teaserYoutubeUrl = updateVideoMetadataRequest.teaserYoutubeUrl?.toString()
        ).let { video -> video.toResponse(
            isWatchLater(video.id),
            watchProgress(video.id),
            ratingSummary(video.id),
            userReview(video.id),
            actorSummaries(video.id)
        ) }
    )

    override fun getApiV1VideosByVideoIdPlayback(
        videoId: UUID
    ): ResponseEntity<PlaybackUrlResponse> = ResponseEntity.ok(
        videoService.createPlayback(videoId).toPlaybackResponse()
    )

    private fun Video.toResponse(
        watchLater: Boolean,
        progress: WatchProgress?,
        ratingSummary: VideoRatingSummary?,
        userReview: UserVideoReview?,
        actorSummaries: List<ActorSummary>
    ) = VideoResponse(
        id = id,
        originalName = originalName,
        title = title,
        description = description,
        releaseYear = releaseYear,
        ageRating = ageRating,
        genres = genres,
        tags = tags,
        actors = actorSummaries.map { it.toResponse() },
        contentType = contentType,
        sizeBytes = sizeBytes,
        durationSeconds = durationSeconds,
        filmCoverUrl = filmCoverUrl?.let(java.net.URI::create),
        teaserVideoId = teaserVideoId,
        teaserYoutubeUrl = teaserYoutubeUrl?.let(java.net.URI::create),
        purpose = VideoResponse.Purpose.valueOf(purpose.name),
        status = status.toApiStatus(),
        watchLater = watchLater,
        watchProgressSeconds = progress?.positionSeconds,
        watchCompleted = progress?.completed ?: false,
        watchUpdatedAt = progress?.updatedAt?.atOffset(ZoneOffset.UTC),
        averageRating = ratingSummary?.averageRating,
        ratingsCount = ratingSummary?.ratingsCount ?: 0,
        userRating = userReview?.rating,
        userReviewComment = userReview?.comment,
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
        updatedAt = updatedAt.atOffset(ZoneOffset.UTC)
    )

    private fun Video.toListItemResponse(
        watchLater: Boolean,
        progress: WatchProgress?,
        ratingSummary: VideoRatingSummary?,
        userReview: UserVideoReview?,
        actorSummaries: List<ActorSummary>
    ) = VideoListItemResponse(
        id = id,
        name = title,
        description = description,
        releaseYear = releaseYear,
        ageRating = ageRating,
        genres = genres,
        tags = tags,
        actors = actorSummaries.map { it.toResponse() },
        durationSeconds = durationSeconds,
        previewUrl = videoService.createPreviewUrl(this)?.url,
        filmCoverUrl = filmCoverUrl?.let(java.net.URI::create),
        teaserVideoId = teaserVideoId,
        teaserYoutubeUrl = teaserYoutubeUrl?.let(java.net.URI::create),
        sizeBytes = sizeBytes,
        watchLater = watchLater,
        watchProgressSeconds = progress?.positionSeconds,
        watchCompleted = progress?.completed ?: false,
        watchUpdatedAt = progress?.updatedAt?.atOffset(ZoneOffset.UTC),
        averageRating = ratingSummary?.averageRating,
        ratingsCount = ratingSummary?.ratingsCount ?: 0,
        userRating = userReview?.rating,
        userReviewComment = userReview?.comment,
        createdAt = createdAt.atOffset(ZoneOffset.UTC)
    )

    private fun isWatchLater(videoId: UUID): Boolean =
        currentUser.idOrNull()?.let { userId ->
            videoId in watchLater.findContainedVideoIds(userId, listOf(videoId))
        } ?: false

    private fun watchLaterVideoIds(videoIds: List<UUID>): Set<UUID> =
        currentUser.idOrNull()?.let { userId ->
            watchLater.findContainedVideoIds(userId, videoIds)
        }.orEmpty()

    private fun watchProgress(videoId: UUID): WatchProgress? =
        currentUser.idOrNull()?.let { userId ->
            watchHistory.findProgress(userId, listOf(videoId))[videoId]
        }

    private fun watchProgress(videoIds: List<UUID>): Map<UUID, WatchProgress> =
        currentUser.idOrNull()?.let { userId ->
            watchHistory.findProgress(userId, videoIds)
        }.orEmpty()

    private fun ratingSummary(videoId: UUID): VideoRatingSummary? =
        reviews.getVideosRatingSummaries(videoIds = listOf(videoId))[videoId]

    private fun ratingSummaries(videoIds: List<UUID>): Map<UUID, VideoRatingSummary> =
        reviews.getVideosRatingSummaries(videoIds = videoIds)

    private fun userReview(videoId: UUID): UserVideoReview? =
        currentUser.idOrNull()?.let { userId ->
            reviews.getUserReviews(userId = userId, videoIds = listOf(videoId))[videoId]
        }

    private fun userReviews(videoIds: List<UUID>): Map<UUID, UserVideoReview> =
        currentUser.idOrNull()?.let { userId ->
            reviews.getUserReviews(userId = userId, videoIds = videoIds)
        }.orEmpty()

    private fun actorSummaries(videoId: UUID): List<ActorSummary> =
        actors.findByVideoIds(listOf(videoId))[videoId].orEmpty()

    private fun actorSummaries(videoIds: List<UUID>): Map<UUID, List<ActorSummary>> =
        actors.findByVideoIds(videoIds)

    private fun ActorSummary.toResponse() = VideoActorResponse(
        id = id,
        fullName = fullName,
        avatarUrl = avatarUrl?.let(java.net.URI::create)
    )

    private fun com.points.velurebackend.video.internal.domain.models.VideoStatus.toApiStatus() =
        VideoStatus.valueOf(name)

    private fun VideoPlayback.toPlaybackResponse() = PlaybackUrlResponse(
        playbackType = PlaybackType.valueOf(type.name),
        playbackUrl = url,
        playlist = playlist,
        expiresAt = expiresAt.atOffset(ZoneOffset.UTC)
    )
}
