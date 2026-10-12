package com.points.velurebackend.video.internal.data.probe

import com.points.velurebackend.video.internal.data.configuration.VideoProbeProperties
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mp4parser.boxes.iso14496.part12.MovieBox
import org.mp4parser.boxes.iso14496.part12.MovieHeaderBox
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.time.Duration
import java.util.Date
import kotlin.test.assertEquals

class Mp4ParserVideoMetadataProbeTest {

    @TempDir
    lateinit var temporaryDirectory: Path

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
