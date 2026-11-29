package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.internal.domain.errors.VideoErrorCode
import com.points.velurebackend.video.internal.domain.errors.VideoException
import com.points.velurebackend.video.internal.domain.events.VideoProcessingRequested
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoPlayback
import com.points.velurebackend.video.internal.domain.models.VideoPlaybackType
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.models.VideoUpload
import com.points.velurebackend.video.internal.domain.models.VideoPurpose
import com.points.velurebackend.video.internal.domain.models.Teaser
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import com.points.velurebackend.core.logging.Loggable
import org.springframework.stereotype.Service
import org.springframework.context.ApplicationEventPublisher
import org.springframework.transaction.annotation.Transactional
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.Year
import java.util.Locale
import java.util.UUID
import kotlin.math.max

@Service
internal class VideoService(
    private val repository: VideoRepository,
    private val storage: VideoStorage,
    private val genreService: GenreService,
    private val eventPublisher: ApplicationEventPublisher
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
        validateUpload(originalName, contentType, sizeBytes)
        val metadata = normalizeMetadata(title, description, releaseYear, ageRating, genres, tags)
        val teaserSource = validateTeaserSource(purpose, teaserVideoId, teaserYoutubeUrl)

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
            filmCoverUrl = normalizeFilmCoverUrl(filmCoverUrl),
            purpose = purpose,
            teaserVideoId = teaserSource.first,
            teaserYoutubeUrl = teaserSource.second,
            previewStatus = VideoPreviewStatus.PENDING,
            hlsManifestObjectKey = null,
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

        val result = try {
            VideoUpload(
                video = repository.save(uploadingVideo),
                partSizeBytes = calculatePartSize(sizeBytes)
            )
        } catch (exception: RuntimeException) {
            runCatching { storage.abortUpload(video.objectKey, uploadId) }
            throw exception
        }
        logger.info { "Video upload created: video_id=${result.video.id}, size_bytes=$sizeBytes" }
        return result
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
        validateCompletedParts(video, parts)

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
            throw VideoException(
                VideoErrorCode.INVALID_STATE,
                "Video cannot be deleted while HLS processing is running"
            )
        }

        if (video.status == VideoStatus.UPLOADING && video.s3UploadId != null) {
            storage.abortUpload(video.objectKey, video.s3UploadId)
        } else {
            storage.deleteObjects(listOfNotNull(video.objectKey, video.previewObjectKey))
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
        val metadata = normalizeMetadata(title, description, releaseYear, ageRating, genres, tags)
        val teaserSource = validateTeaserSource(video.purpose, teaserVideoId, teaserYoutubeUrl, videoId)

        val updated = repository.save(
            video.copy(
                title = metadata.title,
                description = metadata.description,
                releaseYear = metadata.releaseYear,
                ageRating = metadata.ageRating,
                genres = metadata.genres,
                tags = metadata.tags,
                filmCoverUrl = normalizeFilmCoverUrl(filmCoverUrl),
                teaserVideoId = teaserSource.first,
                teaserYoutubeUrl = teaserSource.second,
                updatedAt = Instant.now()
            )
        )
        logger.info { "Video metadata updated: video_id=$videoId" }
        return updated
    }

    @Transactional(readOnly = true)
    fun getVideo(videoId: UUID): Video {
        val video = repository.findById(videoId)
            ?: throw VideoException(VideoErrorCode.NOT_FOUND, "Video was not found")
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
    fun getVideos(page: Int, size: Int, query: String? = null, genre: String? = null, genres: List<String> = emptyList(), ratings: List<Int> = emptyList(), minRating: Int? = null, yearFrom: Int? = null, yearTo: Int? = null): List<Video> {
        validatePage(page, size)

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

        val normalizedGenres = genres.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct()
        val combinedGenres = (normalizedGenres + listOfNotNull(normalizedGenre)).distinct()
        if (normalizedGenres.any { it.length > 100 }) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Genre name is too long")
        }
        if (ratings.any { it !in 1..10 }) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Rating must be between 1 and 10")
        }
        if (minRating != null && minRating !in 1..10) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Minimum rating must be between 1 and 10")
        }
        if (yearFrom != null && yearFrom !in 1888..2100 || yearTo != null && yearTo !in 1888..2100 || yearFrom != null && yearTo != null && yearFrom > yearTo) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Invalid release year range")
        }
        val videos = if (minRating != null || yearFrom != null || yearTo != null) {
            repository.findPageByRanges(page, size, normalizedQuery, combinedGenres, ratings.distinct(), minRating, yearFrom, yearTo)
        } else if (ratings.isNotEmpty()) {
            repository.findPageByRatings(page, size, normalizedQuery, combinedGenres, ratings.distinct())
        } else if (normalizedGenres.isEmpty()) {
            repository.findPage(page, size, normalizedQuery, normalizedGenre)
        } else {
            repository.findPageByGenres(page, size, normalizedQuery, normalizedGenres)
        }
        logger.debug { "Videos listed: page=$page, size=$size, result_count=${videos.size}" }
        return videos
    }

    @Transactional(readOnly = true)
    fun getNewestVideos(page: Int, size: Int): List<Video> {
        validatePage(page, size)
        val videos = repository.findNewestReady(page, size)
        logger.debug { "Newest videos listed: page=$page, size=$size, result_count=${videos.size}" }
        return videos
    }

    @Transactional(readOnly = true)
    fun getRecentTeasers(limit: Int): List<Teaser> {
        if (limit !in 1..MAX_PAGE_SIZE) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Limit must be between 1 and $MAX_PAGE_SIZE")
        }
        return repository.findRecentTeaserFilms(limit).map { video ->
            Teaser(video.id, video.title, video.teaserVideoId, video.teaserYoutubeUrl?.let(::youtubeVideoId))
        }
    }

    @Transactional(readOnly = true)
    fun createPlayback(videoId: UUID): VideoPlayback {
        val video = getVideo(videoId)

        if (video.status != VideoStatus.READY) {
            throw VideoException(
                VideoErrorCode.INVALID_STATE,
                "Video is not ready for playback"
            )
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

    fun createPreviewUrl(video: Video): PresignedUrl? {
        val objectKey = video.previewObjectKey
            ?.takeIf { video.previewStatus == VideoPreviewStatus.READY }
            ?: return null

        return storage.createPlaybackUrl(objectKey)
    }

    fun createPreviewUrl(previewObjectKey: String?): PresignedUrl? =
        previewObjectKey?.let(storage::createPlaybackUrl)

    private fun validatePage(page: Int, size: Int) {
        if (page < 0 || size !in 1..MAX_PAGE_SIZE) {
            throw VideoException(
                VideoErrorCode.INVALID_REQUEST,
                "Page must be non-negative and size must be between 1 and $MAX_PAGE_SIZE"
            )
        }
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

    private fun normalizeFilmCoverUrl(value: String?): String? {
        val url = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val uri = runCatching { java.net.URI.create(url) }.getOrNull()
        if (uri?.scheme != "https" || uri.host.isNullOrBlank() || uri.userInfo != null) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Film cover URL must be a valid HTTPS URL")
        }
        return url
    }

    private fun validateTeaserSource(
        purpose: VideoPurpose,
        teaserVideoId: UUID?,
        teaserYoutubeUrl: String?,
        filmId: UUID? = null
    ): Pair<UUID?, String?> {
        val youtubeUrl = teaserYoutubeUrl?.trim()?.takeIf(String::isNotEmpty)
        if (teaserVideoId != null && youtubeUrl != null || purpose == VideoPurpose.TEASER && (teaserVideoId != null || youtubeUrl != null)) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Exactly one teaser source can be set for a film")
        }
        if (teaserVideoId != null) {
            val teaser = repository.findById(teaserVideoId)
            if (teaser == null || teaser.purpose != VideoPurpose.TEASER || teaser.id == filmId) {
                throw VideoException(VideoErrorCode.INVALID_REQUEST, "Teaser video was not found")
            }
        }
        if (youtubeUrl != null) {
            youtubeVideoId(youtubeUrl)
        }
        return teaserVideoId to youtubeUrl
    }

    private fun youtubeVideoId(url: String): String {
        val uri = runCatching { java.net.URI.create(url) }.getOrNull()
        val host = uri?.host?.lowercase(Locale.ROOT)
        val id = when {
            uri?.scheme != "https" || host == null || uri.userInfo != null -> null
            host == "youtu.be" || host == "www.youtu.be" -> uri.path?.trim('/')
            host == "youtube.com" || host == "www.youtube.com" || host == "m.youtube.com" -> {
                if (uri.path == "/watch") {
                    uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("v=") }?.substringAfter("v=")
                } else {
                    uri.path?.takeIf { it.startsWith("/shorts/") || it.startsWith("/embed/") }?.substringAfterLast('/')
                }
            }
            else -> null
        }
        if (id == null || !id.matches(Regex("[A-Za-z0-9_-]{11}"))) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "YouTube teaser URL is invalid")
        }
        return id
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
            throw VideoException(VideoErrorCode.PROCESSING_FAILED, "HLS manifest does not contain segments")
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
        const val SUPPORTED_CONTENT_TYPE = "video/mp4"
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
