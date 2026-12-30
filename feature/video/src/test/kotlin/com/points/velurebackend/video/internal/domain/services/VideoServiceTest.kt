package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.core.preview.PreviewService
import com.points.velurebackend.core.preview.PreviewStorageException
import com.points.velurebackend.video.internal.domain.events.VideoProcessingRequested
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoPlaybackType
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoFieldError
import com.points.velurebackend.video.internal.errors.VideoInvalidPartsException
import com.points.velurebackend.video.internal.errors.VideoInvalidStateException
import com.points.velurebackend.video.internal.errors.VideoNotFoundException
import com.points.velurebackend.video.internal.errors.VideoProcessingException
import com.points.velurebackend.video.internal.errors.VideoStorageUnavailableException
import com.points.velurebackend.video.internal.errors.VideoValidationException
import java.net.URI
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.context.ApplicationEventPublisher

class VideoServiceTest {

    private val repository: VideoRepository = mock()
    private val storage: VideoStorage = mock()
    private val previews: PreviewService = mock()
    private val genreService: GenreService = mock()
    private val eventPublisher: ApplicationEventPublisher = mock()
    private val service = VideoService(repository, storage, previews, genreService, eventPublisher, VideoValidator())

    @Test
    fun `create upload starts multipart upload and saves metadata`() {
        whenever(storage.initiateUpload(any(), eq("video/mp4"))).thenReturn(UPLOAD_ID)
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }

        val result = service.createUpload(
            originalName = " movie.mp4 ",
            contentType = "video/mp4",
            sizeBytes = VIDEO_SIZE
        )

        assertEquals(VideoStatus.UPLOADING, result.video.status)
        assertEquals("movie.mp4", result.video.originalName)
        assertEquals(UPLOAD_ID, result.video.s3UploadId)
        assertEquals(DEFAULT_PART_SIZE, result.partSizeBytes)
        verify(storage).initiateUpload(result.video.objectKey, "video/mp4")
    }

    @Test
    fun `create part URL rejects part outside expected range`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo(sizeBytes = VIDEO_SIZE))

        val exception = assertThrows<VideoInvalidPartsException> {
            service.createUploadPartUrl(VIDEO_ID, 3)
        }

        assertEquals(VideoErrorCode.INVALID_PARTS, exception.errorCode)
        verify(storage, never()).createUploadPartUrl(any(), any(), any())
    }

    @Test
    fun `complete upload starts background processing and stores actual object size`() {
        val video = uploadingVideo(sizeBytes = VIDEO_SIZE)
        val parts = listOf(
            CompletedUploadPart(1, "etag-1"),
            CompletedUploadPart(2, "etag-2")
        )
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(storage.completeUpload(video.objectKey, UPLOAD_ID, parts)).thenReturn(ACTUAL_VIDEO_SIZE)
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }

        val result = service.completeUpload(VIDEO_ID, parts)

        assertEquals(VideoStatus.PROCESSING, result.status)
        assertEquals(ACTUAL_VIDEO_SIZE, result.sizeBytes)
        assertNull(result.s3UploadId)
        verify(eventPublisher).publishEvent(VideoProcessingRequested(VIDEO_ID))
    }

    @Test
    fun `complete upload rejects missing parts`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo(sizeBytes = VIDEO_SIZE))

        val exception = assertThrows<VideoInvalidPartsException> {
            service.completeUpload(
                VIDEO_ID,
                listOf(CompletedUploadPart(1, "etag-1"))
            )
        }

        assertEquals(VideoErrorCode.INVALID_PARTS, exception.errorCode)
        verify(storage, never()).completeUpload(any(), any(), any())
    }

    @Test
    fun `playback URL is available only for ready video`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo())

        val exception = assertThrows<VideoInvalidStateException> {
            service.createPlayback(VIDEO_ID)
        }

        assertEquals(VideoErrorCode.INVALID_STATE, exception.errorCode)
        verify(storage, never()).createPlaybackUrl(any())
    }

    @Test
    fun `playback URL is returned for ready video`() {
        val video = uploadingVideo().copy(
            s3UploadId = null,
            status = VideoStatus.READY
        )
        val presignedUrl = PresignedUrl(
            URI("http://localhost:9000/videos/video.mp4"),
            Instant.now().plusSeconds(900)
        )
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(storage.createPlaybackUrl(video.objectKey)).thenReturn(presignedUrl)

        val playback = service.createPlayback(VIDEO_ID)

        assertEquals(VideoPlaybackType.MP4, playback.type)
        assertEquals(presignedUrl.url, playback.url)
        assertEquals(presignedUrl.expiresAt, playback.expiresAt)
    }

    @Test
    fun `HLS playback contains signed segment URLs`() {
        val manifestKey = "hls/$VIDEO_ID/index.m3u8"
        val video = uploadingVideo().copy(
            s3UploadId = null,
            hlsManifestObjectKey = manifestKey,
            status = VideoStatus.READY
        )
        val manifest = """
            #EXTM3U
            #EXTINF:6.0,
            segment-00000.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        val segmentUrl = PresignedUrl(
            URI("http://localhost:9000/videos/hls/$VIDEO_ID/segment-00000.ts?signature=test"),
            Instant.now().plusSeconds(900)
        )
        val fallbackUrl = PresignedUrl(
            URI("http://localhost:9000/videos/original.mp4?signature=test"),
            Instant.now().plusSeconds(1_800)
        )
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(storage.getObject(manifestKey)).thenReturn(manifest.toByteArray())
        whenever(storage.createPlaybackUrl("hls/$VIDEO_ID/segment-00000.ts")).thenReturn(segmentUrl)
        whenever(storage.createPlaybackUrl(video.objectKey)).thenReturn(fallbackUrl)

        val playback = service.createPlayback(VIDEO_ID)

        assertEquals(VideoPlaybackType.HLS, playback.type)
        assertEquals(segmentUrl.expiresAt, playback.expiresAt)
        assertEquals(true, playback.playlist?.contains(segmentUrl.url.toASCIIString()))
        assertEquals(fallbackUrl.url, playback.url)
    }

    @Test
    fun `abort upload marks video failed`() {
        val video = uploadingVideo()
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }

        service.abortUpload(VIDEO_ID)

        verify(storage).abortUpload(video.objectKey, UPLOAD_ID)
        val savedVideo = argumentCaptor<Video>()
        verify(repository).save(savedVideo.capture())
        assertEquals(VideoStatus.FAILED, savedVideo.firstValue.status)
        assertNull(savedVideo.firstValue.s3UploadId)
    }

    @Test
    fun `only ready posters are signed and no video playback URL is issued`() {
        val key = VIDEO_ID.toString()
        val video = uploadingVideo().copy(previewObjectKey = key, previewStatus = VideoPreviewStatus.READY)
        val url = URI("https://example.org/poster.jpg")
        whenever(previews.createUrl(key)).thenReturn(url)

        assertNull(service.createPreviewUrl(video.copy(previewStatus = VideoPreviewStatus.PENDING)))
        assertNull(service.createPreviewUrl(video.copy(previewObjectKey = null)))
        assertEquals(url, service.createPreviewUrl(video))
        verify(previews).createUrl(key)
        verifyNoInteractions(storage)
    }

    @Test
    fun `unavailable preview leaves the URL empty without a playback fallback`() {
        val key = VIDEO_ID.toString()
        whenever(previews.createUrl(key, throwOnError = false)).thenReturn(null)
        assertNull(service.createPreviewUrl(key))
        verify(previews).createUrl(key, throwOnError = false)
        verifyNoInteractions(storage)
    }

    @Test
    fun `preview deletion failures retain the video storage error contract`() {
        val key = VIDEO_ID.toString()
        val video = uploadingVideo().copy(status = VideoStatus.READY, s3UploadId = null, previewObjectKey = key)
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        val failure = PreviewStorageException(IllegalStateException("private"))
        whenever(previews.delete(key)).thenThrow(failure)
        val error = assertThrows<VideoStorageUnavailableException> { service.deleteVideo(VIDEO_ID) }
        assertEquals(VideoErrorCode.STORAGE_UNAVAILABLE, error.errorCode)
        assertEquals(failure, error.cause)
    }

    @Test
    fun `delete video removes original preview and database record`() {
        val video = uploadingVideo().copy(
            s3UploadId = null,
            previewObjectKey = "previews/$VIDEO_ID/poster.jpg",
            previewStatus = VideoPreviewStatus.READY,
            status = VideoStatus.READY
        )
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)

        service.deleteVideo(VIDEO_ID)

        verify(previews).delete(video.previewObjectKey!!)
        verify(storage).deleteObjects(listOf(video.objectKey))
        verify(storage).deleteObjectsByPrefix("hls/$VIDEO_ID/")
        verify(repository).delete(video)
    }

    @Test
    fun `delete uploading video aborts multipart upload and removes database record`() {
        val video = uploadingVideo()
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)

        service.deleteVideo(VIDEO_ID)

        verify(storage).abortUpload(video.objectKey, UPLOAD_ID)
        verify(storage, never()).deleteObjects(any())
        verify(repository).delete(video)
    }

    @Test
    fun `get videos returns requested page`() {
        val expected = listOf(uploadingVideo())
        whenever(repository.findPage(OffsetPagination.build(10, 17), null, null)).thenReturn(expected)

        assertEquals(expected, service.getVideos(OffsetPagination.build(10, 17)))
    }

    @Test
    fun `get videos normalizes search query`() {
        val expected = listOf(uploadingVideo())
        whenever(repository.findPage(OffsetPagination.build(10, 0), "my movie", null)).thenReturn(expected)

        assertEquals(expected, service.getVideos(OffsetPagination.build(10, 0), "  MY MOVIE  "))
    }

    @Test
    fun `get videos normalizes genre filter`() {
        val expected = listOf(uploadingVideo())
        whenever(repository.findPage(OffsetPagination.build(10, 0), null, "драма")).thenReturn(expected)

        assertEquals(expected, service.getVideos(OffsetPagination.build(10, 0), genre = "  ДРАМА  "))
    }

    @Test
    fun `get videos searches across selected genres`() {
        val expected = listOf(uploadingVideo())
        whenever(repository.findPageByGenres(OffsetPagination.build(10, 0), "my movie", listOf("драма", "комедия"))).thenReturn(expected)

        assertEquals(
            expected,
            service.getVideos(OffsetPagination.build(10, 0), " MY MOVIE ", genres = listOf(" Драма ", "КОМЕДИЯ", "драма"))
        )
    }

    @Test
    fun `get videos applies selected rating buckets with genres`() {
        val expected = listOf(uploadingVideo())
        whenever(repository.findPageByRatings(OffsetPagination.build(10, 0), "my movie", listOf("драма"), listOf(7, 8))).thenReturn(expected)

        assertEquals(
            expected,
            service.getVideos(OffsetPagination.build(10, 0), " MY MOVIE ", genres = listOf("Драма"), ratings = listOf(7, 8, 7))
        )
    }

    @Test
    fun `get videos applies minimum rating and release year range`() {
        val expected = listOf(uploadingVideo())
        whenever(repository.findPageByRanges(OffsetPagination.build(10, 0), "movie", listOf("драма"), emptyList(), 7, 1990, 2020)).thenReturn(expected)

        assertEquals(
            expected,
            service.getVideos(OffsetPagination.build(10, 0), " MOVIE ", genres = listOf("Драма"), minRating = 7, yearFrom = 1990, yearTo = 2020)
        )
    }

    @Test
    fun `get newest videos returns requested ready page`() {
        val expected = listOf(uploadingVideo().copy(status = VideoStatus.READY))
        whenever(repository.findNewestReady(OffsetPagination.build(12, 0))).thenReturn(expected)

        assertEquals(expected, service.getNewestVideos(OffsetPagination.build(12, 0)))
        verify(repository).findNewestReady(OffsetPagination.build(12, 0))
    }

    @Test
    fun `update metadata normalizes and saves values`() {
        val video = uploadingVideo()
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }
        whenever(genreService.findName(any())).thenAnswer { it.getArgument<String>(0) }

        val result = service.updateMetadata(
            videoId = VIDEO_ID,
            title = "  Северный свет  ",
            description = "  История экспедиции.  ",
            releaseYear = 2025,
            ageRating = 12,
            genres = listOf(" Документальный ", "Документальный", "Путешествия"),
            tags = listOf("север", "экспедиция"),
            filmCoverUrl = " https://images.example.com/cover.jpg "
        )

        assertEquals("Северный свет", result.title)
        assertEquals("История экспедиции.", result.description)
        assertEquals(listOf("Документальный", "Путешествия"), result.genres)
        assertEquals(12, result.ageRating)
        assertEquals("https://images.example.com/cover.jpg", result.filmCoverUrl)
    }

    @Test
    fun `update metadata rejects non https cover URL`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo())

        val exception = assertThrows<VideoValidationException> {
            service.updateMetadata(VIDEO_ID, "Фильм", "", 2026, 0, emptyList(), emptyList(), "http://example.com/cover.jpg")
        }

        assertEquals(VideoErrorCode.INVALID_REQUEST, exception.errorCode)
        verify(repository, never()).save(any())
    }

    @Test
    fun `youtube teaser is saved and listed with video id`() {
        val video = uploadingVideo().copy(status = VideoStatus.READY)
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }
        whenever(repository.findRecentTeaserFilms(OffsetPagination.build(10, 0))).thenReturn(
            listOf(video.copy(teaserYoutubeUrl = "https://www.youtube.com/watch?v=M7lc1UVf-VE"))
        )

        val updated = service.updateMetadata(
            VIDEO_ID, "Фильм", "", 2026, 0, emptyList(), emptyList(),
            teaserYoutubeUrl = "https://www.youtube.com/watch?v=M7lc1UVf-VE"
        )

        assertEquals("https://www.youtube.com/watch?v=M7lc1UVf-VE", updated.teaserYoutubeUrl)
        assertEquals("M7lc1UVf-VE", service.getRecentTeasers(OffsetPagination.build(10, 0)).single().youtubeVideoId)
    }

    @Test
    fun `uploaded teaser must have teaser purpose`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo())
        val otherVideoId = UUID.randomUUID()
        whenever(repository.findById(otherVideoId)).thenReturn(uploadingVideo().copy(id = otherVideoId))

        val exception = assertThrows<VideoValidationException> {
            service.updateMetadata(
                VIDEO_ID, "Фильм", "", 2026, 0, emptyList(), emptyList(),
                teaserVideoId = otherVideoId
            )
        }

        assertEquals(VideoErrorCode.INVALID_REQUEST, exception.errorCode)
        verify(repository, never()).save(any())
    }

    @Test
    fun `update metadata rejects negative age rating`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo())

        val exception = assertThrows<VideoValidationException> {
            service.updateMetadata(VIDEO_ID, "Фильм", "", 2026, -1, emptyList(), emptyList())
        }

        assertEquals(VideoErrorCode.INVALID_REQUEST, exception.errorCode)
        verify(repository, never()).save(any())
    }

    @Test
    fun `missing video and inactive upload prevent storage operations`() {
        assertThrows<VideoNotFoundException> { service.getVideo(VIDEO_ID) }
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo().copy(s3UploadId = null))
        assertThrows<VideoInvalidStateException> { service.abortUpload(VIDEO_ID) }
        verifyNoInteractions(storage)
    }

    @Test
    fun `processing video cannot be deleted`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo().copy(status = VideoStatus.PROCESSING))
        assertThrows<VideoInvalidStateException> { service.deleteVideo(VIDEO_ID) }
        verify(repository, never()).delete(any())
        verifyNoInteractions(storage)
    }

    @Test
    fun `empty HLS manifest reports processing error`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(
            uploadingVideo().copy(status = VideoStatus.READY, hlsManifestObjectKey = "hls/index.m3u8")
        )
        whenever(storage.getObject("hls/index.m3u8")).thenReturn("#EXTM3U".toByteArray())
        val error = assertThrows<VideoProcessingException> { service.createPlayback(VIDEO_ID) }
        assertEquals(VideoErrorCode.PROCESSING_FAILED, error.errorCode)
        verify(storage, never()).createPlaybackUrl(any())
    }

    @Test
    fun `invalid upload never reaches repositories or storage`() {
        val error = assertThrows<VideoValidationException> {
            service.createUpload("", "text/plain", 0, title = " ", genres = listOf("Drama"))
        }
        assertEquals(listOf("original_name", "content_type", "size_bytes", "title"), error.fieldErrors.map { it.fieldName })
        verifyNoInteractions(repository, genreService, storage)
    }

    @Test
    fun `missing genre and teaser reported together`() {
        val error = assertThrows<VideoValidationException> {
            service.createUpload("a.mp4", "video/mp4", 1, genres = listOf("unknown"), teaserVideoId = VIDEO_ID)
        }
        assertEquals(listOf(
            VideoFieldError("genres", VideoErrorCode.UNKNOWN_GENRE),
            VideoFieldError("teaser_video_id", VideoErrorCode.TEASER_NOT_FOUND),
        ), error.fieldErrors)
        verify(repository, never()).save(any())
        verifyNoInteractions(storage)
    }

    @Test
    fun `failed cleanup preserves original write error`() {
        val failure = IllegalStateException("write failed")
        val cleanup = VideoStorageUnavailableException(IllegalStateException("cleanup failed"))
        whenever(storage.initiateUpload(any(), any())).thenReturn(UPLOAD_ID)
        whenever(repository.save(any())).thenThrow(failure)
        whenever(storage.abortUpload(any(), any())).thenThrow(cleanup)
        val error = assertThrows<IllegalStateException> { service.createUpload("a.mp4", "video/mp4", 1) }
        assertEquals(failure, error)
        assertEquals(listOf(cleanup), error.suppressed.toList())
    }

    @Test
    fun `storage failure is not replaced by a failed status write`() {
        val failure = VideoStorageUnavailableException(IllegalStateException("storage failed"))
        val write = IllegalStateException("save failed")
        whenever(storage.initiateUpload(any(), any())).thenThrow(failure)
        whenever(repository.save(any())).thenThrow(write)
        val error = assertThrows<VideoStorageUnavailableException> { service.createUpload("a.mp4", "video/mp4", 1) }
        assertEquals(failure, error)
        assertEquals(listOf(write), error.suppressed.toList())
    }

    private fun uploadingVideo(sizeBytes: Long = DEFAULT_PART_SIZE) = Video(
        id = VIDEO_ID,
        objectKey = "originals/$VIDEO_ID/source.mp4",
        s3UploadId = UPLOAD_ID,
        originalName = "movie.mp4",
        title = "Movie",
        description = "",
        releaseYear = 2026,
        ageRating = 0,
        genres = emptyList(),
        tags = emptyList(),
        contentType = "video/mp4",
        sizeBytes = sizeBytes,
        durationSeconds = null,
        previewObjectKey = null,
        previewStatus = VideoPreviewStatus.PENDING,
        hlsManifestObjectKey = null,
        status = VideoStatus.UPLOADING,
        createdAt = Instant.parse("2026-10-12T10:00:00Z"),
        updatedAt = Instant.parse("2026-10-12T10:00:00Z")
    )

    private fun playbackUrl() = PresignedUrl(
        url = PLAYBACK_URI,
        expiresAt = Instant.now().plusSeconds(900)
    )

    private companion object {
        val VIDEO_ID: UUID = UUID.fromString("2d418f1d-5d37-4140-afe8-f810c1c80b82")
        const val UPLOAD_ID = "multipart-upload-id"
        const val DEFAULT_PART_SIZE = 10L * 1024 * 1024
        const val VIDEO_SIZE = 15L * 1024 * 1024
        const val ACTUAL_VIDEO_SIZE = VIDEO_SIZE - 1024
        val PLAYBACK_URI: URI = URI("http://localhost:9000/videos/video.mp4")
    }
}
