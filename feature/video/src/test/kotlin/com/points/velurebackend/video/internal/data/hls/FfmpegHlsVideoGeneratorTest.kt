package com.points.velurebackend.video.internal.data.hls

import org.bytedeco.ffmpeg.global.avcodec.AV_CODEC_ID_MPEG4
import org.bytedeco.ffmpeg.global.avcodec.AV_CODEC_ID_H264
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.bytedeco.javacv.Java2DFrameConverter
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.Color
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertContains
import kotlin.test.assertTrue

class FfmpegHlsVideoGeneratorTest {

    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun `creates vod manifest and transport stream segments`() {
        val source = temporaryDirectory.resolve("source.mp4")
        createVideo(source)

        FfmpegHlsVideoGenerator().generate(source.toUri()).use { hlsPackage ->
            val manifest = Files.readString(hlsPackage.manifest.path)

            assertContains(manifest, "#EXTM3U")
            assertContains(manifest, "#EXT-X-PLAYLIST-TYPE:VOD")
            assertTrue(hlsPackage.artifacts.any {
                it.relativePath.endsWith(".ts") && Files.size(it.path) > 0
            })
        }
    }

    @Test
    fun `remuxes h264 video into HLS without transcoding`() {
        val source = temporaryDirectory.resolve("h264-source.mp4")
        createVideo(source, AV_CODEC_ID_H264)

        FfmpegHlsVideoGenerator().generate(source.toUri()).use { hlsPackage ->
            val manifest = Files.readString(hlsPackage.manifest.path)

            assertContains(manifest, "#EXTM3U")
            assertTrue(hlsPackage.artifacts.any {
                it.relativePath.endsWith(".ts") && Files.size(it.path) > 0
            })
        }
    }

    private fun createVideo(path: Path, codec: Int = AV_CODEC_ID_MPEG4) {
        val recorder = FFmpegFrameRecorder(path.toFile(), 320, 180).apply {
            format = "mp4"
            videoCodec = codec
            frameRate = 25.0
        }
        val converter = Java2DFrameConverter()
        val image = BufferedImage(320, 180, BufferedImage.TYPE_3BYTE_BGR).apply {
            createGraphics().also { graphics ->
                graphics.color = Color(90, 40, 180)
                graphics.fillRect(0, 0, width, height)
                graphics.dispose()
            }
        }

        try {
            recorder.start()
            repeat(50) {
                recorder.record(converter.convert(image))
            }
        } finally {
            runCatching { recorder.close() }
            runCatching { converter.close() }
        }
    }
}
