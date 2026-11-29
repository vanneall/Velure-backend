package com.points.velurebackend.video.internal.domain.models

import java.time.Instant
import java.util.UUID

internal data class Video(
    val id: UUID,
    val objectKey: String,
    val s3UploadId: String?,
    val originalName: String,
    val title: String,
    val description: String,
    val releaseYear: Int,
    val ageRating: Int,
    val genres: List<String>,
    val tags: List<String>,
    val contentType: String,
    val sizeBytes: Long,
    val durationSeconds: Long?,
    val previewObjectKey: String?,
    val previewStatus: VideoPreviewStatus,
    val hlsManifestObjectKey: String?,
    val status: VideoStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
    val filmCoverUrl: String? = null,
    val purpose: VideoPurpose = VideoPurpose.FILM,
    val teaserVideoId: UUID? = null,
    val teaserYoutubeUrl: String? = null
)
