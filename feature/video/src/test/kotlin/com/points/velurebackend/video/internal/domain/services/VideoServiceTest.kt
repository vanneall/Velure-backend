package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.internal.domain.errors.VideoErrorCode
import com.points.velurebackend.video.internal.domain.errors.VideoException
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.probe.VideoMetadataProbe
import com.points.velurebackend.video.internal.domain.preview.VideoPreviewGenerator
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.net.URI
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VideoServiceTest {

    private val repository: VideoRepository = mock()
    private val storage: VideoStorage = mock()
    private val metadataProbe: VideoMetadataProbe = mock()
    private val previewGenerator: VideoPreviewGenerator = mock()
    private val genreService: GenreService = mock()
    private val service = VideoService(repository, storage, metadataProbe, previewGenerator, genreService)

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

        val exception = assertThrows<VideoException> {
            service.createUploadPartUrl(VIDEO_ID, 3)
        }

        assertEquals(VideoErrorCode.INVALID_PARTS, exception.errorCode)
        verify(storage, never()).createUploadPartUrl(any(), any(), any())
    }

    @Test
    fun `complete upload marks video ready and stores actual object size`() {
        val video = uploadingVideo(sizeBytes = VIDEO_SIZE)
        val parts = listOf(
            CompletedUploadPart(1, "etag-1"),
            CompletedUploadPart(2, "etag-2")
        )
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(storage.completeUpload(video.objectKey, UPLOAD_ID, parts)).thenReturn(ACTUAL_VIDEO_SIZE)
        whenever(storage.createPlaybackUrl(video.objectKey)).thenReturn(playbackUrl())
        whenever(metadataProbe.getDurationSeconds(PLAYBACK_URI)).thenReturn(VIDEO_DURATION_SECONDS)
        whenever(previewGenerator.generate(PLAYBACK_URI, 10)).thenReturn(PREVIEW_BYTES)
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }

        val result = service.completeUpload(VIDEO_ID, parts)

        assertEquals(VideoStatus.READY, result.status)
        assertEquals(ACTUAL_VIDEO_SIZE, result.sizeBytes)
        assertEquals(VIDEO_DURATION_SECONDS, result.durationSeconds)
        assertEquals(VideoPreviewStatus.READY, result.previewStatus)
        assertEquals("previews/$VIDEO_ID/poster.jpg", result.previewObjectKey)
        assertNull(result.s3UploadId)
        verify(storage).putObject(result.previewObjectKey!!, "image/jpeg", PREVIEW_BYTES)
    }

    @Test
    fun `complete upload keeps video ready when preview generation fails`() {
        val video = uploadingVideo(sizeBytes = VIDEO_SIZE)
        val parts = listOf(
            CompletedUploadPart(1, "etag-1"),
            CompletedUploadPart(2, "etag-2")
        )
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(storage.completeUpload(video.objectKey, UPLOAD_ID, parts)).thenReturn(ACTUAL_VIDEO_SIZE)
        whenever(storage.createPlaybackUrl(video.objectKey)).thenReturn(playbackUrl())
        whenever(metadataProbe.getDurationSeconds(PLAYBACK_URI)).thenReturn(VIDEO_DURATION_SECONDS)
        whenever(previewGenerator.generate(PLAYBACK_URI, 10)).thenThrow(IllegalStateException("no frame"))
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }

        val result = service.completeUpload(VIDEO_ID, parts)

        assertEquals(VideoStatus.READY, result.status)
        assertEquals(VideoPreviewStatus.FAILED, result.previewStatus)
        assertNull(result.previewObjectKey)
        verify(storage, never()).putObject(any(), any(), any())
    }

    @Test
    fun `complete upload marks video failed when metadata probing fails`() {
        val video = uploadingVideo(sizeBytes = VIDEO_SIZE)
        val parts = listOf(
            CompletedUploadPart(1, "etag-1"),
            CompletedUploadPart(2, "etag-2")
        )
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(storage.completeUpload(video.objectKey, UPLOAD_ID, parts)).thenReturn(ACTUAL_VIDEO_SIZE)
        whenever(storage.createPlaybackUrl(video.objectKey)).thenReturn(playbackUrl())
        whenever(metadataProbe.getDurationSeconds(PLAYBACK_URI)).thenThrow(
            VideoException(VideoErrorCode.PROCESSING_FAILED, "Video metadata probing failed")
        )
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }

        val exception = assertThrows<VideoException> {
            service.completeUpload(VIDEO_ID, parts)
        }

        assertEquals(VideoErrorCode.PROCESSING_FAILED, exception.errorCode)
        val savedVideo = argumentCaptor<Video>()
        verify(repository).save(savedVideo.capture())
        assertEquals(VideoStatus.FAILED, savedVideo.firstValue.status)
        assertNull(savedVideo.firstValue.s3UploadId)
    }

    @Test
    fun `complete upload rejects missing parts`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo(sizeBytes = VIDEO_SIZE))

        val exception = assertThrows<VideoException> {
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

        val exception = assertThrows<VideoException> {
            service.createPlaybackUrl(VIDEO_ID)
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

        assertEquals(presignedUrl, service.createPlaybackUrl(VIDEO_ID))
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
    fun `delete video removes original preview and database record`() {
        val video = uploadingVideo().copy(
            s3UploadId = null,
            previewObjectKey = "previews/$VIDEO_ID/poster.jpg",
            previewStatus = VideoPreviewStatus.READY,
            status = VideoStatus.READY
        )
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)

        service.deleteVideo(VIDEO_ID)

        verify(storage).deleteObjects(listOf(video.objectKey, video.previewObjectKey!!))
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
        whenever(repository.findPage(1, 10, null, null)).thenReturn(expected)

        assertEquals(expected, service.getVideos(1, 10))
    }

    @Test
    fun `get videos normalizes search query`() {
        val expected = listOf(uploadingVideo())
        whenever(repository.findPage(0, 10, "my movie", null)).thenReturn(expected)

        assertEquals(expected, service.getVideos(0, 10, "  MY MOVIE  "))
    }

    @Test
    fun `get videos normalizes genre filter`() {
        val expected = listOf(uploadingVideo())
        whenever(repository.findPage(0, 10, null, "драма")).thenReturn(expected)

        assertEquals(expected, service.getVideos(0, 10, genre = "  ДРАМА  "))
    }

    @Test
    fun `get videos rejects size above maximum`() {
        val exception = assertThrows<VideoException> {
            service.getVideos(page = 0, size = 101)
        }

        assertEquals(VideoErrorCode.INVALID_REQUEST, exception.errorCode)
        verify(repository, never()).findPage(any(), any(), anyOrNull(), anyOrNull())
    }

    @Test
    fun `update metadata normalizes and saves values`() {
        val video = uploadingVideo()
        whenever(repository.findById(VIDEO_ID)).thenReturn(video)
        whenever(repository.save(any())).thenAnswer { invocation -> invocation.getArgument(0) }
        whenever(genreService.requireExistingNames(listOf("Документальный", "Путешествия")))
            .thenReturn(listOf("Документальный", "Путешествия"))

        val result = service.updateMetadata(
            videoId = VIDEO_ID,
            title = "  Северный свет  ",
            description = "  История экспедиции.  ",
            releaseYear = 2025,
            ageRating = 12,
            genres = listOf(" Документальный ", "Документальный", "Путешествия"),
            tags = listOf("север", "экспедиция")
        )

        assertEquals("Северный свет", result.title)
        assertEquals("История экспедиции.", result.description)
        assertEquals(listOf("Документальный", "Путешествия"), result.genres)
        assertEquals(12, result.ageRating)
    }

    @Test
    fun `update metadata rejects negative age rating`() {
        whenever(repository.findById(VIDEO_ID)).thenReturn(uploadingVideo())

        val exception = assertThrows<VideoException> {
            service.updateMetadata(VIDEO_ID, "Фильм", "", 2026, -1, emptyList(), emptyList())
        }

        assertEquals(VideoErrorCode.INVALID_REQUEST, exception.errorCode)
        verify(repository, never()).save(any())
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
        const val VIDEO_DURATION_SECONDS = 542L
        val PREVIEW_BYTES = byteArrayOf(1, 2, 3)
        val PLAYBACK_URI: URI = URI("http://localhost:9000/videos/video.mp4")
    }
}
