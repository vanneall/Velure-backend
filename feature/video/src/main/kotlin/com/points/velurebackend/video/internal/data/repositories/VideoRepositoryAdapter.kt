package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.data.entities.VideoEntity
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
internal class VideoRepositoryAdapter(
    private val repository: JpaVideoRepository
) : VideoRepository {

    override fun save(video: Video): Video = repository.save(video.toEntity()).toDomain()

    override fun findById(id: UUID): Video? = repository.findById(id).orElse(null)?.toDomain()

    override fun findPage(page: Int, size: Int, query: String?): List<Video> = (query
        ?.let { repository.searchByOriginalName(it, PageRequest.of(page, size)) }
        ?: repository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size)))
        .content
        .map { it.toDomain() }

    override fun delete(video: Video) {
        repository.deleteById(video.id)
    }

    private fun Video.toEntity() = VideoEntity(
        id = id,
        objectKey = objectKey,
        s3UploadId = s3UploadId,
        originalName = originalName,
        contentType = contentType,
        sizeBytes = sizeBytes,
        durationSeconds = durationSeconds,
        previewObjectKey = previewObjectKey,
        previewStatus = previewStatus,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun VideoEntity.toDomain() = Video(
        id = id,
        objectKey = objectKey,
        s3UploadId = s3UploadId,
        originalName = originalName,
        contentType = contentType,
        sizeBytes = sizeBytes,
        durationSeconds = durationSeconds,
        previewObjectKey = previewObjectKey,
        previewStatus = previewStatus,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
