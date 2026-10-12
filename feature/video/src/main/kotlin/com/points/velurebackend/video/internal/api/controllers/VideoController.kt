package com.points.velurebackend.video.internal.api.controllers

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
import com.points.velurebackend.video.internal.api.generated.model.VideoResponse
import com.points.velurebackend.video.internal.api.generated.model.VideoStatus
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoPlayback
import com.points.velurebackend.video.internal.domain.services.VideoService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
internal class VideoController(
    private val videoService: VideoService
) : VideoApi {

    override fun getApiV1Videos(
        page: Int,
        size: Int,
        query: String?,
        genre: String?
    ): ResponseEntity<VideoListResponse> =
        ResponseEntity.ok(
            VideoListResponse(
                items = videoService.getVideos(page, size, query, genre).map { it.toListItemResponse() }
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
            tags = createVideoUploadRequest.tags.orEmpty()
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

        return ResponseEntity.ok(video.toResponse())
    }

    override fun deleteApiV1VideosByVideoIdUploads(videoId: UUID): ResponseEntity<Unit> {
        videoService.abortUpload(videoId)
        return ResponseEntity.noContent().build()
    }

    override fun getApiV1VideosByVideoId(videoId: UUID): ResponseEntity<VideoResponse> =
        ResponseEntity.ok(videoService.getVideo(videoId).toResponse())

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
            tags = updateVideoMetadataRequest.tags
        ).toResponse()
    )

    override fun getApiV1VideosByVideoIdPlayback(
        videoId: UUID
    ): ResponseEntity<PlaybackUrlResponse> = ResponseEntity.ok(
        videoService.createPlayback(videoId).toPlaybackResponse()
    )

    private fun Video.toResponse() = VideoResponse(
        id = id,
        originalName = originalName,
        title = title,
        description = description,
        releaseYear = releaseYear,
        ageRating = ageRating,
        genres = genres,
        tags = tags,
        contentType = contentType,
        sizeBytes = sizeBytes,
        status = status.toApiStatus(),
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
        updatedAt = updatedAt.atOffset(ZoneOffset.UTC)
    )

    private fun Video.toListItemResponse() = VideoListItemResponse(
        id = id,
        name = title,
        description = description,
        releaseYear = releaseYear,
        ageRating = ageRating,
        genres = genres,
        tags = tags,
        durationSeconds = durationSeconds,
        previewUrl = videoService.createPreviewUrl(this)?.url,
        sizeBytes = sizeBytes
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
