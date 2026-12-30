package com.points.velurebackend.video.internal.data.probe

import com.points.velurebackend.video.internal.data.configuration.VideoProbeProperties
import com.points.velurebackend.video.internal.errors.VideoProcessingException
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.time.Duration
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mp4parser.boxes.iso14496.part12.MovieBox
import org.mp4parser.boxes.iso14496.part12.MovieHeaderBox

class Mp4ParserVideoMetadataProbeTest {

    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun `download failure keeps original cause`() {
        val probe = Mp4ParserVideoMetadataProbe(VideoProbeProperties(Duration.ofSeconds(5)))
        val error = assertFailsWith<VideoProcessingException> {
            probe.getDurationSeconds(temporaryDirectory.resolve("missing.mp4").toUri())
        }
        assertNotNull(error.cause)
        assertEquals("Video metadata parsing failed", error.message)
    }

    @Test
    fun `absent movie header reports missing metadata`() {
        val probe = Mp4ParserVideoMetadataProbe(VideoProbeProperties(Duration.ofSeconds(5)))
        val video = java.nio.file.Files.createFile(temporaryDirectory.resolve("empty.mp4"))
        val error = assertFailsWith<VideoProcessingException> { probe.getDurationSeconds(video.toUri()) }
        assertEquals("Video does not contain duration metadata", error.message)
    }

    @Test
    fun `reads rounded duration from MP4 movie header`() {
        val video = temporaryDirectory.resolve("video.mp4")
        val movieHeader = MovieHeaderBox().apply {
            creationTime = Date(0)
            modificationTime = Date(0)
            timescale = 1_000
            duration = 12_500
            nextTrackId = 1
        }
        val movie = MovieBox().apply { addBox(movieHeader) }
        FileChannel.open(
            video,
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE
        ).use(movie::getBox)
        val probe = Mp4ParserVideoMetadataProbe(
            VideoProbeProperties(timeout = Duration.ofSeconds(5))
        )

        assertEquals(13, probe.getDurationSeconds(video.toUri()))
    }
}
