package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.internal.domain.errors.VideoErrorCode
import com.points.velurebackend.video.internal.domain.errors.VideoException
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.models.VideoUpload
import com.points.velurebackend.video.internal.domain.preview.VideoPreviewGenerator
import com.points.velurebackend.video.internal.domain.probe.VideoMetadataProbe
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.Year
import java.util.Locale
import java.util.UUID
import kotlin.math.max

@Service
internal class VideoService(
    private val repository: VideoRepository,
    private val storage: VideoStorage,
    private val metadataProbe: VideoMetadataProbe,
    private val previewGenerator: VideoPreviewGenerator,
    private val genreService: GenreService
) {

    @Transactional
    fun createUpload(
        originalName: String,
        contentType: String,
        sizeBytes: Long,
        title: String = originalName.substringBeforeLast('.'),
        description: String = "",
        releaseYear: Int = Year.now().value,
        ageRating: Int = 0,
        genres: List<String> = emptyList(),
        tags: List<String> = emptyList()
    ): VideoUpload {
        validateUpload(originalName, contentType, sizeBytes)
        val metadata = normalizeMetadata(title, description, releaseYear, ageRating, genres, tags)

        val videoId = UUID.randomUUID()
        val now = Instant.now()
        val video = Video(
            id = videoId,
            objectKey = "originals/$videoId/source.mp4",
            s3UploadId = null,
            originalName = originalName.trim(),
            title = metadata.title,
            description = metadata.description,
            releaseYear = metadata.releaseYear,
            ageRating = metadata.ageRating,
            genres = metadata.genres,
            tags = metadata.tags,
            contentType = contentType,
            sizeBytes = sizeBytes,
            durationSeconds = null,
            previewObjectKey = null,
            previewStatus = VideoPreviewStatus.PENDING,
            status = VideoStatus.FAILED,
            createdAt = now,
            updatedAt = now
        )

        val uploadId = try {
            storage.initiateUpload(video.objectKey, video.contentType)
        } catch (exception: VideoException) {
            runCatching { repository.save(video) }
            throw exception
        }

        val uploadingVideo = video.copy(
            s3UploadId = uploadId,
            status = VideoStatus.UPLOADING
        )

        return try {
            VideoUpload(
                video = repository.save(uploadingVideo),
                partSizeBytes = calculatePartSize(sizeBytes)
            )
        } catch (exception: RuntimeException) {
            runCatching { storage.abortUpload(video.objectKey, uploadId) }
            throw exception
        }
    }

    @Transactional(readOnly = true)
    fun createUploadPartUrl(videoId: UUID, partNumber: Int): PresignedUrl {
        val video = uploadingVideo(videoId)
        val maximumPartNumber = expectedPartCount(video.sizeBytes)

        if (partNumber !in 1..maximumPartNumber) {
            throw VideoException(
                VideoErrorCode.INVALID_PARTS,
                "Part number must be between 1 and $maximumPartNumber"
            )
        }

        return storage.createUploadPartUrl(
            objectKey = video.objectKey,
            uploadId = requireNotNull(video.s3UploadId),
            partNumber = partNumber
        )
    }

    fun completeUpload(videoId: UUID, parts: List<CompletedUploadPart>): Video {
        val video = uploadingVideo(videoId)
        validateCompletedParts(video, parts)

        val actualSize = storage.completeUpload(
            objectKey = video.objectKey,
            uploadId = requireNotNull(video.s3UploadId),
            parts = parts
        )

        val completedVideo = video.copy(
            s3UploadId = null,
            sizeBytes = actualSize,
            updatedAt = Instant.now()
        )

        val (source, durationSeconds) = try {
            val source = storage.createPlaybackUrl(video.objectKey).url
            source to metadataProbe.getDurationSeconds(source)
        } catch (exception: VideoException) {
            repository.save(completedVideo.copy(status = VideoStatus.FAILED))
            throw exception
        } catch (exception: RuntimeException) {
            repository.save(completedVideo.copy(status = VideoStatus.FAILED))
            throw VideoException(
                VideoErrorCode.PROCESSING_FAILED,
                "Video metadata probing failed",
                exception
            )
        }

        val previewObjectKey = "previews/$videoId/poster.jpg"
        val previewStatus = try {
            val preview = previewGenerator.generate(
                source = source,
                timestampSeconds = previewTimestamp(durationSeconds)
            )
            storage.putObject(previewObjectKey, PREVIEW_CONTENT_TYPE, preview)
            VideoPreviewStatus.READY
        } catch (_: Exception) {
            VideoPreviewStatus.FAILED
        }

        return repository.save(
            completedVideo.copy(
                durationSeconds = durationSeconds,
                previewObjectKey = previewObjectKey.takeIf { previewStatus == VideoPreviewStatus.READY },
                previewStatus = previewStatus,
                status = VideoStatus.READY
            )
        )
    }

    @Transactional
    fun abortUpload(videoId: UUID) {
        val video = uploadingVideo(videoId)

        storage.abortUpload(video.objectKey, requireNotNull(video.s3UploadId))
        repository.save(
            video.copy(
                s3UploadId = null,
                status = VideoStatus.FAILED,
                updatedAt = Instant.now()
            )
        )
    }

    @Transactional
    fun deleteVideo(videoId: UUID) {
        val video = getVideo(videoId)

        if (video.status == VideoStatus.UPLOADING && video.s3UploadId != null) {
            storage.abortUpload(video.objectKey, video.s3UploadId)
        } else {
            storage.deleteObjects(listOfNotNull(video.objectKey, video.previewObjectKey))
        }

        repository.delete(video)
    }

    @Transactional
    fun updateMetadata(
        videoId: UUID,
        title: String,
        description: String,
        releaseYear: Int,
        ageRating: Int,
        genres: List<String>,
        tags: List<String>
    ): Video {
        val video = getVideo(videoId)
        val metadata = normalizeMetadata(title, description, releaseYear, ageRating, genres, tags)

        return repository.save(
            video.copy(
                title = metadata.title,
                description = metadata.description,
                releaseYear = metadata.releaseYear,
                ageRating = metadata.ageRating,
                genres = metadata.genres,
                tags = metadata.tags,
                updatedAt = Instant.now()
            )
        )
    }

    @Transactional(readOnly = true)
    fun getVideo(videoId: UUID): Video = repository.findById(videoId)
        ?: throw VideoException(VideoErrorCode.NOT_FOUND, "Video was not found")

    @Transactional(readOnly = true)
    fun getVideos(page: Int, size: Int, query: String? = null, genre: String? = null): List<Video> {
        if (page < 0 || size !in 1..MAX_PAGE_SIZE) {
            throw VideoException(
                VideoErrorCode.INVALID_REQUEST,
                "Page must be non-negative and size must be between 1 and $MAX_PAGE_SIZE"
            )
        }

        val normalizedQuery = query
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
        val normalizedGenre = genre
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }

        if (normalizedQuery != null && normalizedQuery.length > MAX_FILE_NAME_LENGTH) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Search query is too long")
        }

        return repository.findPage(page, size, normalizedQuery, normalizedGenre)
    }

    @Transactional(readOnly = true)
    fun createPlaybackUrl(videoId: UUID): PresignedUrl {
        val video = getVideo(videoId)

        if (video.status != VideoStatus.READY) {
            throw VideoException(
                VideoErrorCode.INVALID_STATE,
                "Video is not ready for playback"
            )
        }

        return storage.createPlaybackUrl(video.objectKey)
    }

    fun createPreviewUrl(video: Video): PresignedUrl? {
        val objectKey = video.previewObjectKey
            ?.takeIf { video.previewStatus == VideoPreviewStatus.READY }
            ?: return null

        return storage.createPlaybackUrl(objectKey)
    }

    private fun uploadingVideo(videoId: UUID): Video {
        val video = getVideo(videoId)

        if (video.status != VideoStatus.UPLOADING || video.s3UploadId == null) {
            throw VideoException(
                VideoErrorCode.INVALID_STATE,
                "Video does not have an active upload"
            )
        }

        return video
    }

    private fun validateUpload(originalName: String, contentType: String, sizeBytes: Long) {
        if (originalName.isBlank() || originalName.length > MAX_FILE_NAME_LENGTH) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Video file name is invalid")
        }

        if (contentType != SUPPORTED_CONTENT_TYPE) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Only video/mp4 is supported")
        }

        if (sizeBytes !in 1..MAX_OBJECT_SIZE_BYTES) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Video size is invalid")
        }
    }

    private fun normalizeMetadata(
        title: String,
        description: String,
        releaseYear: Int,
        ageRating: Int,
        genres: List<String>,
        tags: List<String>
    ): NormalizedMetadata {
        val normalizedTitle = title.trim()
        val normalizedDescription = description.trim()
        val genreNames = normalizeLabels(genres, "genres")
        val normalizedGenres = if (genreNames.isEmpty()) {
            emptyList()
        } else {
            genreService.requireExistingNames(genreNames)
        }
        val normalizedTags = normalizeLabels(tags, "tags")

        if (normalizedTitle.isEmpty() || normalizedTitle.length > MAX_TITLE_LENGTH) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Video title is invalid")
        }
        if (normalizedDescription.length > MAX_DESCRIPTION_LENGTH) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Video description is too long")
        }
        if (releaseYear !in MIN_RELEASE_YEAR..MAX_RELEASE_YEAR) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Video release year is invalid")
        }
        if (ageRating < 0) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Age rating must be non-negative")
        }

        return NormalizedMetadata(
            title = normalizedTitle,
            description = normalizedDescription,
            releaseYear = releaseYear,
            ageRating = ageRating,
            genres = normalizedGenres,
            tags = normalizedTags
        )
    }

    private fun normalizeLabels(values: List<String>, field: String): List<String> {
        val normalized = values.map(String::trim).filter(String::isNotEmpty).distinct()
        if (normalized.size > MAX_LABEL_COUNT || normalized.any { it.length > MAX_LABEL_LENGTH }) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Video $field are invalid")
        }
        return normalized
    }

    private fun validateCompletedParts(video: Video, parts: List<CompletedUploadPart>) {
        val expectedPartNumbers = (1..expectedPartCount(video.sizeBytes)).toList()
        val actualPartNumbers = parts.map(CompletedUploadPart::partNumber)

        if (actualPartNumbers != expectedPartNumbers || parts.any { it.etag.isBlank() }) {
            throw VideoException(
                VideoErrorCode.INVALID_PARTS,
                "Completed parts must contain every part exactly once and in ascending order"
            )
        }
    }

    private fun expectedPartCount(sizeBytes: Long): Int {
        val partSize = calculatePartSize(sizeBytes)
        return ((sizeBytes + partSize - 1) / partSize).toInt()
    }

    private fun previewTimestamp(durationSeconds: Long): Long = when {
        durationSeconds <= 1 -> 0
        else -> (durationSeconds / 10).coerceIn(1, MAX_PREVIEW_TIMESTAMP_SECONDS)
    }

    private fun calculatePartSize(sizeBytes: Long): Long {
        val minimumRequiredPartSize = (sizeBytes + MAX_MULTIPART_PARTS - 1) / MAX_MULTIPART_PARTS
        val roundedPartSize = (
            (minimumRequiredPartSize + MEBIBYTE_BYTES - 1) / MEBIBYTE_BYTES
            ) * MEBIBYTE_BYTES

        return max(DEFAULT_PART_SIZE_BYTES, roundedPartSize)
    }

    private companion object {
        const val SUPPORTED_CONTENT_TYPE = "video/mp4"
        const val PREVIEW_CONTENT_TYPE = "image/jpeg"
        const val MAX_PREVIEW_TIMESTAMP_SECONDS = 10L
        const val MAX_FILE_NAME_LENGTH = 255
        const val MAX_TITLE_LENGTH = 255
        const val MAX_DESCRIPTION_LENGTH = 5_000
        const val MIN_RELEASE_YEAR = 1888
        const val MAX_RELEASE_YEAR = 2100
        const val MAX_LABEL_COUNT = 20
        const val MAX_LABEL_LENGTH = 50
        const val MAX_MULTIPART_PARTS = 10_000L
        const val MAX_PAGE_SIZE = 100
        const val MEBIBYTE_BYTES = 1_048_576L
        const val DEFAULT_PART_SIZE_BYTES = 10L * MEBIBYTE_BYTES
        const val MAX_OBJECT_SIZE_BYTES = 5L * 1024 * 1024 * 1024 * 1024
    }

    private data class NormalizedMetadata(
        val title: String,
        val description: String,
        val releaseYear: Int,
        val ageRating: Int,
        val genres: List<String>,
        val tags: List<String>
    )
}
