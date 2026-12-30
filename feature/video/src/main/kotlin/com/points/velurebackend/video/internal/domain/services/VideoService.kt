package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.core.preview.PreviewService
import com.points.velurebackend.core.preview.PreviewStorageException
import com.points.velurebackend.video.internal.domain.events.VideoProcessingRequested
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import com.points.velurebackend.video.internal.domain.models.Teaser
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoPlayback
import com.points.velurebackend.video.internal.domain.models.VideoPlaybackType
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.models.VideoPurpose
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.models.VideoUpload
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoFieldError
import com.points.velurebackend.video.internal.errors.VideoInvalidStateException
import com.points.velurebackend.video.internal.errors.VideoNotFoundException
import com.points.velurebackend.video.internal.errors.VideoProcessingException
import com.points.velurebackend.video.internal.errors.VideoStorageUnavailableException
import com.points.velurebackend.video.internal.errors.VideoValidationException
import java.net.URI
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.Year
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
internal class VideoService(
    private val repository: VideoRepository,
    private val storage: VideoStorage,
    private val previews: PreviewService,
    private val genreService: GenreService,
    private val eventPublisher: ApplicationEventPublisher,
    private val validator: VideoValidator,
) : Loggable() {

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
        tags: List<String> = emptyList(),
        filmCoverUrl: String? = null,
        purpose: VideoPurpose = VideoPurpose.FILM,
        teaserVideoId: UUID? = null,
        teaserYoutubeUrl: String? = null
    ): VideoUpload {
        val metadata = resolveReferences(
            validator.normalizeMetadata(
                VideoMetadata(title, description, releaseYear, ageRating, genres, tags, filmCoverUrl, teaserVideoId, teaserYoutubeUrl),
                purpose,
                UploadFile(originalName, contentType, sizeBytes),
            )
        )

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
            filmCoverUrl = metadata.filmCoverUrl,
            purpose = purpose,
            teaserVideoId = metadata.teaserVideoId,
            teaserYoutubeUrl = metadata.teaserYoutubeUrl,
            previewStatus = VideoPreviewStatus.PENDING,
            hlsManifestObjectKey = null,
            status = VideoStatus.FAILED,
            createdAt = now,
            updatedAt = now
        )

        val uploadId = try {
            storage.initiateUpload(video.objectKey, video.contentType)
        } catch (exception: VideoStorageUnavailableException) {
            runCatching { repository.save(video) }.onFailure(exception::addSuppressed)
            throw exception
        }

        val uploadingVideo = video.copy(
            s3UploadId = uploadId,
            status = VideoStatus.UPLOADING
        )

        val result = try {
            VideoUpload(
                video = repository.save(uploadingVideo),
                partSizeBytes = calculatePartSize(sizeBytes)
            )
        } catch (exception: RuntimeException) {
            runCatching { storage.abortUpload(video.objectKey, uploadId) }.onFailure(exception::addSuppressed)
            throw exception
        }
        logger.info { "Video upload created: video_id=${result.video.id}, size_bytes=$sizeBytes" }
        return result
    }

    @Transactional(readOnly = true)
    fun createUploadPartUrl(videoId: UUID, partNumber: Int): PresignedUrl {
        val video = uploadingVideo(videoId)
        val maximumPartNumber = expectedPartCount(video.sizeBytes)

        validator.validatePartNumber(partNumber, maximumPartNumber)

        val result = storage.createUploadPartUrl(
            objectKey = video.objectKey,
            uploadId = requireNotNull(video.s3UploadId),
            partNumber = partNumber
        )
        logger.debug { "Upload part URL created: video_id=$videoId, part_number=$partNumber" }
        return result
    }

    @Transactional
    fun completeUpload(videoId: UUID, parts: List<CompletedUploadPart>): Video {
        val video = uploadingVideo(videoId)
        validator.validateCompletedParts(parts, expectedPartCount(video.sizeBytes))

        val actualSize = storage.completeUpload(
            objectKey = video.objectKey,
            uploadId = requireNotNull(video.s3UploadId),
            parts = parts
        )

        val processingVideo = repository.save(video.copy(
            s3UploadId = null,
            sizeBytes = actualSize,
            status = VideoStatus.PROCESSING,
            updatedAt = Instant.now()
        ))
        eventPublisher.publishEvent(VideoProcessingRequested(videoId))
        logger.info { "Video upload completed: video_id=$videoId, parts_count=${parts.size}" }
        return processingVideo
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
        logger.info { "Video upload aborted: video_id=$videoId" }
    }

    @Transactional
    fun deleteVideo(videoId: UUID) {
        val video = getVideo(videoId)

        if (video.status == VideoStatus.PROCESSING) {
            throw VideoInvalidStateException("Video cannot be deleted while HLS processing is running")
        }

        if (video.status == VideoStatus.UPLOADING && video.s3UploadId != null) {
            storage.abortUpload(video.objectKey, video.s3UploadId)
        } else {
            video.previewObjectKey?.let(::deletePreview)
            storage.deleteObjects(listOf(video.objectKey))
            storage.deleteObjectsByPrefix("hls/$videoId/")
        }

        repository.delete(video)
        logger.info { "Video deleted: video_id=$videoId" }
    }

    @Transactional
    fun updateMetadata(
        videoId: UUID,
        title: String,
        description: String,
        releaseYear: Int,
        ageRating: Int,
        genres: List<String>,
        tags: List<String>,
        filmCoverUrl: String? = null,
        teaserVideoId: UUID? = null,
        teaserYoutubeUrl: String? = null
    ): Video {
        val video = getVideo(videoId)
        val metadata = resolveReferences(
            validator.normalizeMetadata(
                VideoMetadata(title, description, releaseYear, ageRating, genres, tags, filmCoverUrl, teaserVideoId, teaserYoutubeUrl),
                video.purpose,
            ),
            videoId,
        )

        val updated = repository.save(
            video.copy(
                title = metadata.title,
                description = metadata.description,
                releaseYear = metadata.releaseYear,
                ageRating = metadata.ageRating,
                genres = metadata.genres,
                tags = metadata.tags,
                filmCoverUrl = metadata.filmCoverUrl,
                teaserVideoId = metadata.teaserVideoId,
                teaserYoutubeUrl = metadata.teaserYoutubeUrl,
                updatedAt = Instant.now()
            )
        )
        logger.info { "Video metadata updated: video_id=$videoId" }
        return updated
    }

    @Transactional(readOnly = true)
    fun getVideo(videoId: UUID): Video {
        val video = repository.findById(videoId)
            ?: throw VideoNotFoundException()
        logger.debug { "Video loaded: video_id=$videoId, status=${video.status}" }
        return video
    }

    @Transactional(readOnly = true)
    fun exists(videoId: UUID): Boolean = repository.existsById(videoId)

    @Transactional(readOnly = true)
    fun findExistingIds(videoIds: Collection<UUID>): Set<UUID> = repository.findExistingIds(videoIds)

    @Transactional(readOnly = true)
    fun getVideosByIds(videoIds: List<UUID>): List<Video> {
        if (videoIds.isEmpty()) return emptyList()

        val videosById = repository.findAllByIds(videoIds).associateBy(Video::id)
        return videoIds.mapNotNull(videosById::get)
    }

    @Transactional(readOnly = true)
    fun getVideos(
        pagination: OffsetPagination,
        query: String? = null,
        genre: String? = null,
        genres: List<String> = emptyList(),
        ratings: List<Int> = emptyList(),
        minRating: Int? = null,
        yearFrom: Int? = null,
        yearTo: Int? = null,
    ): List<Video> {
        val normalizedQuery = query
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
        val normalizedGenre = genre
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }

        val normalizedGenres = genres.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct()
        val combinedGenres = (normalizedGenres + listOfNotNull(normalizedGenre)).distinct()
        validator.validateFilters(normalizedQuery, normalizedGenre, normalizedGenres, ratings, minRating, yearFrom, yearTo)
        val videos = if (minRating != null || yearFrom != null || yearTo != null) {
            repository.findPageByRanges(pagination, normalizedQuery, combinedGenres, ratings.distinct(), minRating, yearFrom, yearTo)
        } else if (ratings.isNotEmpty()) {
            repository.findPageByRatings(pagination, normalizedQuery, combinedGenres, ratings.distinct())
        } else if (normalizedGenres.isEmpty()) {
            repository.findPage(pagination, normalizedQuery, normalizedGenre)
        } else {
            repository.findPageByGenres(pagination, normalizedQuery, normalizedGenres)
        }
        logger.debug { "Videos listed: limit=${pagination.limit}, offset=${pagination.offset}, result_count=${videos.size}" }
        return videos
    }

    @Transactional(readOnly = true)
    fun getNewestVideos(pagination: OffsetPagination): List<Video> {
        val videos = repository.findNewestReady(pagination)
        logger.debug { "Newest videos listed: limit=${pagination.limit}, offset=${pagination.offset}, result_count=${videos.size}" }
        return videos
    }

    @Transactional(readOnly = true)
    fun getRecentTeasers(pagination: OffsetPagination): List<Teaser> {
        return repository.findRecentTeaserFilms(pagination).map { video ->
            Teaser(video.id, video.title, video.teaserVideoId, video.teaserYoutubeUrl?.let(validator::youtubeVideoId))
        }
    }

    @Transactional(readOnly = true)
    fun createPlayback(videoId: UUID): VideoPlayback {
        val video = getVideo(videoId)

        if (video.status != VideoStatus.READY) {
            throw VideoInvalidStateException("Video is not ready for playback")
        }

        val manifestObjectKey = video.hlsManifestObjectKey
        if (manifestObjectKey == null) {
            val original = storage.createPlaybackUrl(video.objectKey)
            val playback = VideoPlayback(
                type = VideoPlaybackType.MP4,
                url = original.url,
                playlist = null,
                expiresAt = original.expiresAt
            )
            logger.debug { "Playback URL created: video_id=$videoId, type=MP4" }
            return playback
        }

        return createSignedHlsPlayback(manifestObjectKey, video.objectKey).also {
            logger.debug { "Playback URL created: video_id=$videoId, type=HLS" }
        }
    }

    fun createPreviewUrl(video: Video): URI? =
        createPreviewUrl(video.previewObjectKey?.takeIf { video.previewStatus == VideoPreviewStatus.READY })

    fun createPreviewUrl(previewObjectKey: String?): URI? =
        previewObjectKey?.let { previews.createUrl(it) }

    private fun deletePreview(objectKey: String) = try {
        previews.delete(objectKey)
    } catch (exception: PreviewStorageException) {
        throw VideoStorageUnavailableException(exception)
    }

    private fun uploadingVideo(videoId: UUID): Video {
        val video = getVideo(videoId)

        if (video.status != VideoStatus.UPLOADING || video.s3UploadId == null) {
            throw VideoInvalidStateException("Video does not have an active upload")
        }

        return video
    }

    private fun resolveReferences(metadata: VideoMetadata, filmId: UUID? = null): VideoMetadata {
        val genres = metadata.genres.map(genreService::findName)
        val errors = buildList {
            if (null in genres) add(VideoFieldError("genres", VideoErrorCode.UNKNOWN_GENRE))
            metadata.teaserVideoId?.let { id ->
                if (id == filmId || repository.findById(id)?.purpose != VideoPurpose.TEASER) {
                    add(VideoFieldError("teaser_video_id", VideoErrorCode.TEASER_NOT_FOUND))
                }
            }
        }
        if (errors.isNotEmpty()) throw VideoValidationException(errors)
        return metadata.copy(genres = genres.filterNotNull().distinct())
    }

    private fun expectedPartCount(sizeBytes: Long): Int {
        val partSize = calculatePartSize(sizeBytes)
        return ((sizeBytes + partSize - 1) / partSize).toInt()
    }

    private fun createSignedHlsPlayback(
        manifestObjectKey: String,
        fallbackObjectKey: String
    ): VideoPlayback {
        val manifest = storage.getObject(manifestObjectKey).toString(StandardCharsets.UTF_8)
        val prefix = manifestObjectKey.substringBeforeLast('/')
        val signedSegments = mutableListOf<PresignedUrl>()
        val signedManifest = manifest.lineSequence().joinToString("\n") { line ->
            val segment = line.trim()
            if (segment.isEmpty() || segment.startsWith('#')) {
                line
            } else {
                val signed = storage.createPlaybackUrl("$prefix/$segment")
                signedSegments += signed
                signed.url.toASCIIString()
            }
        }
        if (signedSegments.isEmpty()) {
            throw VideoProcessingException("HLS manifest does not contain segments")
        }
        val fallback = storage.createPlaybackUrl(fallbackObjectKey)

        return VideoPlayback(
            type = VideoPlaybackType.HLS,
            url = fallback.url,
            playlist = signedManifest,
            expiresAt = minOf(fallback.expiresAt, signedSegments.minOf(PresignedUrl::expiresAt))
        )
    }

    private fun calculatePartSize(sizeBytes: Long): Long {
        val minimumRequiredPartSize = (sizeBytes + MAX_MULTIPART_PARTS - 1) / MAX_MULTIPART_PARTS
        val roundedPartSize = (
            (minimumRequiredPartSize + MEBIBYTE_BYTES - 1) / MEBIBYTE_BYTES
            ) * MEBIBYTE_BYTES

        return max(DEFAULT_PART_SIZE_BYTES, roundedPartSize)
    }

    private companion object {
        const val MAX_MULTIPART_PARTS = 10_000L
        const val MEBIBYTE_BYTES = 1_048_576L
        const val DEFAULT_PART_SIZE_BYTES = 10L * MEBIBYTE_BYTES
    }
}
