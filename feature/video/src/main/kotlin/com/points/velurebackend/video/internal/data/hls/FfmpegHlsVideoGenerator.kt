package com.points.velurebackend.video.internal.data.hls

import com.points.velurebackend.video.internal.domain.hls.HlsArtifact
import com.points.velurebackend.video.internal.domain.hls.HlsPackage
import com.points.velurebackend.video.internal.domain.hls.HlsVideoGenerator
import org.bytedeco.ffmpeg.global.avcodec
import org.bytedeco.ffmpeg.global.avutil
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import kotlin.io.path.extension
import kotlin.io.path.name

@Component
internal class FfmpegHlsVideoGenerator : HlsVideoGenerator {

    override fun generate(source: URI): HlsPackage {
        val directory = Files.createTempDirectory("velure-hls-")

        try {
            if (!tryRemux(source, directory)) {
                clearDirectory(directory)
                transcode(source, directory)
            }

            val artifacts = Files.list(directory).use { paths ->
                paths
                    .filter(Files::isRegularFile)
                    .sorted()
                    .map { path ->
                        HlsArtifact(
                            relativePath = path.name,
                            contentType = contentType(path),
                            path = path
                        )
                    }
                    .toList()
            }
            val manifestArtifact = artifacts.singleOrNull { it.relativePath == MANIFEST_FILE_NAME }
                ?: error("FFmpeg did not create an HLS manifest")
            check(artifacts.any { it.relativePath.endsWith(SEGMENT_EXTENSION) }) {
                "FFmpeg did not create HLS segments"
            }

            return TemporaryHlsPackage(directory, artifacts, manifestArtifact)
        } catch (exception: Exception) {
            deleteDirectory(directory)
            throw exception
        }
    }

    private fun tryRemux(source: URI, directory: Path): Boolean {
        val grabber = FFmpegFrameGrabber(source.toString())
        var recorder: FFmpegFrameRecorder? = null

        return try {
            grabber.start()
            if (!supportsHlsRemux(grabber)) return false

            recorder = FFmpegFrameRecorder(
                directory.resolve(MANIFEST_FILE_NAME).toString(),
                grabber.imageWidth,
                grabber.imageHeight,
                grabber.audioChannels
            ).apply {
                format = HLS_FORMAT
                configureHls(directory)
            }
            recorder.start(grabber.formatContext)
            while (true) {
                val packet = grabber.grabPacket() ?: break
                recorder.recordPacket(packet)
            }
            recorder.stop()
            recorder = null
            grabber.stop()
            logger.info("HLS stream copy completed for {}", source)
            true
        } catch (exception: Exception) {
            logger.warn("HLS stream copy is unavailable for {}, falling back to transcoding", source, exception)
            false
        } finally {
            runCatching { recorder?.close() }
            runCatching { grabber.close() }
        }
    }

    private fun supportsHlsRemux(grabber: FFmpegFrameGrabber): Boolean {
        val formatContext = grabber.formatContext
        var hasVideo = false

        for (index in 0 until formatContext.nb_streams()) {
            val codec = formatContext.streams(index).codecpar()
            when (codec.codec_type()) {
                avutil.AVMEDIA_TYPE_VIDEO -> {
                    hasVideo = true
                    if (codec.codec_id() != avcodec.AV_CODEC_ID_H264) return false
                }
                avutil.AVMEDIA_TYPE_AUDIO -> {
                    if (codec.codec_id() != avcodec.AV_CODEC_ID_AAC) return false
                }
            }
        }

        return hasVideo
    }

    private fun transcode(source: URI, directory: Path) {
        val grabber = FFmpegFrameGrabber(source.toString())
        var recorder: FFmpegFrameRecorder? = null

        try {
            grabber.start()
            val width = evenDimension(grabber.imageWidth)
            val height = evenDimension(grabber.imageHeight)
            check(width > 0 && height > 0) { "Video does not contain a decodable image stream" }

            recorder = FFmpegFrameRecorder(
                directory.resolve(MANIFEST_FILE_NAME).toString(),
                width,
                height,
                grabber.audioChannels
            ).apply {
                format = HLS_FORMAT
                videoCodec = avcodec.AV_CODEC_ID_H264
                pixelFormat = avutil.AV_PIX_FMT_YUV420P
                videoBitrate = chooseVideoBitrate(width, height)
                frameRate = grabber.frameRate.takeIf { it > 0 } ?: DEFAULT_FRAME_RATE
                gopSize = (frameRate * SEGMENT_DURATION_SECONDS).toInt()
                setVideoOption("preset", "veryfast")
                setVideoOption("crf", "23")
                configureHls(directory)

                if (grabber.audioChannels > 0) {
                    audioCodec = avcodec.AV_CODEC_ID_AAC
                    audioBitrate = AUDIO_BITRATE
                    sampleRate = grabber.sampleRate.takeIf { it > 0 } ?: DEFAULT_SAMPLE_RATE
                }
            }

            recorder.start()
            while (true) {
                val frame = grabber.grab() ?: break
                recorder.timestamp = grabber.timestamp
                recorder.record(frame)
            }
            recorder.stop()
            recorder = null
            grabber.stop()
        } finally {
            runCatching { recorder?.close() }
            runCatching { grabber.close() }
        }
    }

    private fun FFmpegFrameRecorder.configureHls(directory: Path) {
        setOption("hls_time", SEGMENT_DURATION_SECONDS.toString())
        setOption("hls_playlist_type", "vod")
        setOption("hls_segment_filename", directory.resolve(SEGMENT_FILE_PATTERN).toString())
        setOption("hls_flags", "independent_segments")
    }

    private fun evenDimension(value: Int): Int = value - value.mod(2)

    private fun chooseVideoBitrate(width: Int, height: Int): Int = when {
        width * height >= 1_920 * 1_080 -> 5_000_000
        width * height >= 1_280 * 720 -> 2_800_000
        else -> 1_200_000
    }

    private fun contentType(path: Path): String = when (path.extension.lowercase()) {
        "m3u8" -> HLS_CONTENT_TYPE
        "ts" -> MPEG_TS_CONTENT_TYPE
        else -> "application/octet-stream"
    }

    private class TemporaryHlsPackage(
        private val directory: Path,
        override val artifacts: List<HlsArtifact>,
        override val manifest: HlsArtifact
    ) : HlsPackage {
        override fun close() = deleteDirectory(directory)
    }

    private companion object {
        const val HLS_FORMAT = "hls"
        const val MANIFEST_FILE_NAME = "index.m3u8"
        const val SEGMENT_FILE_PATTERN = "segment-%05d.ts"
        const val SEGMENT_EXTENSION = ".ts"
        const val HLS_CONTENT_TYPE = "application/vnd.apple.mpegurl"
        const val MPEG_TS_CONTENT_TYPE = "video/mp2t"
        const val SEGMENT_DURATION_SECONDS = 6
        const val DEFAULT_FRAME_RATE = 25.0
        const val DEFAULT_SAMPLE_RATE = 44_100
        const val AUDIO_BITRATE = 128_000
        val logger = LoggerFactory.getLogger(FfmpegHlsVideoGenerator::class.java)

        fun clearDirectory(directory: Path) {
            if (!Files.exists(directory)) return
            Files.list(directory).use { paths ->
                paths.forEach { path ->
                    if (Files.isDirectory(path)) deleteDirectory(path) else Files.deleteIfExists(path)
                }
            }
        }

        fun deleteDirectory(directory: Path) {
            if (!Files.exists(directory)) return
            Files.walk(directory).use { paths ->
                paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
            }
        }
    }
}
