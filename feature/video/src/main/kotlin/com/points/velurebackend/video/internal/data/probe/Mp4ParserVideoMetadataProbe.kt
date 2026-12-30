package com.points.velurebackend.video.internal.data.probe

import com.points.velurebackend.video.internal.data.configuration.VideoProbeProperties
import com.points.velurebackend.video.internal.domain.probe.VideoMetadataProbe
import com.points.velurebackend.video.internal.errors.VideoProcessingException
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlin.math.roundToLong
import org.mp4parser.IsoFile
import org.mp4parser.boxes.iso14496.part12.MovieHeaderBox
import org.mp4parser.tools.Path
import org.springframework.stereotype.Component

@Component
internal class Mp4ParserVideoMetadataProbe(
    private val properties: VideoProbeProperties
) : VideoMetadataProbe {

    override fun getDurationSeconds(source: URI): Long {
        val temporaryFile = Files.createTempFile("velure-video-", ".mp4")

        return try {
            download(source, temporaryFile)
            readDuration(temporaryFile)
        } catch (exception: VideoProcessingException) {
            throw exception
        } catch (exception: Exception) {
            throw VideoProcessingException("Video metadata parsing failed", exception)
        } finally {
            Files.deleteIfExists(temporaryFile)
        }
    }

    private fun download(source: URI, target: java.nio.file.Path) {
        val timeoutMillis = properties.timeout.toMillis().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val connection = source.toURL().openConnection().apply {
            connectTimeout = timeoutMillis
            readTimeout = timeoutMillis
        }

        connection.getInputStream().use { input ->
            Files.newOutputStream(target, StandardOpenOption.TRUNCATE_EXISTING).use { output ->
                input.copyTo(output)
            }
        }
    }

    private fun readDuration(source: java.nio.file.Path): Long = IsoFile(source.toString()).use { file ->
        val header = Path.getPath<MovieHeaderBox>(file, "moov/mvhd")
            ?: throw VideoProcessingException("Video does not contain duration metadata")
        val duration = header.duration.toDouble() / header.timescale

        if (!duration.isFinite() || duration < 0) {
            throw VideoProcessingException("Video duration is invalid")
        }

        duration.roundToLong()
    }
}
