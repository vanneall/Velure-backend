package com.points.velurebackend.video.internal.data.preview

import org.bytedeco.ffmpeg.global.avcodec.AV_CODEC_ID_MPEG4
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.bytedeco.javacv.Java2DFrameConverter
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.assertEquals

class FfmpegVideoPreviewGeneratorTest {

    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun `generates 640 by 360 jpeg from video frame`() {
        val video = temporaryDirectory.resolve("source.mp4")
        createVideo(video)

        val previewBytes = FfmpegVideoPreviewGenerator().generate(video.toUri(), 0)
        val preview = ImageIO.read(ByteArrayInputStream(previewBytes))

        assertEquals(640, preview.width)
        assertEquals(360, preview.height)
    }

    private fun createVideo(path: Path) {
        val recorder = FFmpegFrameRecorder(path.toFile(), 320, 180).apply {
            format = "mp4"
            videoCodec = AV_CODEC_ID_MPEG4
            frameRate = 25.0
        }
        val converter = Java2DFrameConverter()
        val image = BufferedImage(320, 180, BufferedImage.TYPE_3BYTE_BGR).apply {
            createGraphics().also { graphics ->
                graphics.color = Color(30, 90, 180)
                graphics.fillRect(0, 0, width, height)
                graphics.dispose()
            }
        }

        try {
            recorder.start()
            repeat(10) {
                recorder.record(converter.convert(image))
            }
        } finally {
            runCatching { recorder.close() }
            runCatching { converter.close() }
        }
    }
}
