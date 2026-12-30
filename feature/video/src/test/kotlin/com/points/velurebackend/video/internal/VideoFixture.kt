package com.points.velurebackend.video.internal

import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import java.time.Instant
import java.util.UUID

internal fun uploadingVideo(id: UUID) = Video(
    id = id, objectKey = "movie", s3UploadId = "upload", originalName = "a.mp4",
    title = "A", description = "", releaseYear = 2020, ageRating = 0, genres = emptyList(),
    tags = emptyList(), contentType = "video/mp4", sizeBytes = 10, durationSeconds = null,
    previewObjectKey = null, previewStatus = VideoPreviewStatus.PENDING, hlsManifestObjectKey = null,
    status = VideoStatus.UPLOADING, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH,
)
