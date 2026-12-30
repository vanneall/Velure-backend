package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.core.preview.PreviewService
import com.points.velurebackend.core.preview.PreviewStorageException
import com.points.velurebackend.video.internal.domain.events.VideoProcessingRequested
import com.points.velurebackend.video.internal.domain.hls.HlsArtifact
import com.points.velurebackend.video.internal.domain.hls.HlsPackage
import com.points.velurebackend.video.internal.domain.hls.HlsVideoGenerator
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.preview.VideoPreviewGenerator
import com.points.velurebackend.video.internal.domain.probe.VideoMetadataProbe
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals

class VideoProcessingServiceTest {

    @TempDir
    lateinit var temporaryDirectory: Path

    private val repository: VideoRepository = mock()
    private val storage: VideoStorage = mock()
    private val previews: PreviewService = mock()
    private val metadataProbe: VideoMetadataProbe = mock()
    private val previewGenerator: VideoPreviewGenerator = mock()
    private val hlsGenerator: HlsVideoGenerator = mock()
    private val service = VideoProcessingService(
        repository,
        storage,
        previews,
        metadataProbe,
        previewGenerator,
        hlsGenerator
    )

    @Test
    fun `processing stores HLS artifacts and marks video ready`() {
        val video = processVideo(posterUploadFails = false)
        assertEquals(VideoPreviewStatus.READY, video.previewStatus)
        assertEquals(VIDEO_ID.toString(), video.previewObjectKey)
    }

    @Test
    fun `failed poster upload does not block HLS playback`() {
        val video = processVideo(posterUploadFails = true)
        assertEquals(VideoPreviewStatus.FAILED, video.previewStatus)
        assertEquals(null, video.previewObjectKey)
    }

    private fun processVideo(posterUploadFails: Boolean): Video {
        val video = processingVideo()
        val source = URI("http://localhost:9000/videos/source.mp4")
        val segmentPath = Files.write(temporaryDirectory.resolve("segment-00000.ts"), byteArrayOf(1))
        val manifestPath = Files.writeString(temporaryDirectory.resolve("index.m3u8"), "#EXTM3U")
        val segment = HlsArtifact("segment-00000.ts", "video/mp2t", segmentPath)
        val manifest = HlsArtifact("index.m3u8", "application/vnd.apple.mpegurl", manifestPath)
        val hlsPackage: HlsPackage = mock()

        var storedVideo = video
        whenever(repository.findById(VIDEO_ID)).thenAnswer { storedVideo }
        whenever(repository.save(any())).thenAnswer {
            it.getArgument<Video>(0).also { savedVideo -> storedVideo = savedVideo }
        }
        whenever(storage.createPlaybackUrl(video.objectKey)).thenReturn(
            PresignedUrl(source, Instant.now().plusSeconds(3600))
        )
        whenever(metadataProbe.getDurationSeconds(source)).thenReturn(120)
        val poster = byteArrayOf(2)
        whenever(previewGenerator.generate(source, 10)).thenReturn(poster)
        val upload = whenever(previews.upload(VIDEO_ID, poster))
        if (posterUploadFails) {
            upload.thenThrow(PreviewStorageException(IllegalStateException()))
        } else {
            upload.thenReturn(VIDEO_ID.toString())
        }
        whenever(hlsGenerator.generate(source)).thenReturn(hlsPackage)
        whenever(hlsPackage.artifacts).thenReturn(listOf(manifest, segment))
        whenever(hlsPackage.manifest).thenReturn(manifest)

        service.process(VideoProcessingRequested(VIDEO_ID))

        verify(storage).putObject("hls/$VIDEO_ID/segment-00000.ts", "video/mp2t", segmentPath)
        verify(storage).putObject("hls/$VIDEO_ID/index.m3u8", "application/vnd.apple.mpegurl", manifestPath)
        verify(hlsPackage).close()
        val saved = argumentCaptor<Video>()
        verify(repository, org.mockito.kotlin.times(2)).save(saved.capture())
        assertEquals(VideoStatus.READY, saved.lastValue.status)
        assertEquals("hls/$VIDEO_ID/index.m3u8", saved.lastValue.hlsManifestObjectKey)
        assertEquals(120, saved.lastValue.durationSeconds)
        return saved.lastValue
    }

    private fun processingVideo() = Video(
        id = VIDEO_ID,
        objectKey = "originals/$VIDEO_ID/source.mp4",
        s3UploadId = null,
        originalName = "movie.mp4",
        title = "Movie",
        description = "",
        releaseYear = 2026,
        ageRating = 0,
        genres = emptyList(),
        tags = emptyList(),
        contentType = "video/mp4",
        sizeBytes = 1024,
        durationSeconds = null,
        previewObjectKey = null,
        previewStatus = VideoPreviewStatus.PENDING,
        hlsManifestObjectKey = null,
        status = VideoStatus.PROCESSING,
        createdAt = Instant.parse("2026-10-12T10:00:00Z"),
        updatedAt = Instant.parse("2026-10-12T10:00:00Z")
    )

    private companion object {
        val VIDEO_ID: UUID = UUID.fromString("2d418f1d-5d37-4140-afe8-f810c1c80b82")
    }
}
