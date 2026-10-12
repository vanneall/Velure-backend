package com.points.velurebackend.video.internal.data.preview

import com.points.velurebackend.video.internal.domain.preview.VideoPreviewGenerator
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.Java2DFrameConverter
import org.springframework.stereotype.Component
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.URI
import javax.imageio.ImageIO
import kotlin.math.max

@Component
internal class FfmpegVideoPreviewGenerator : VideoPreviewGenerator {

    override fun generate(source: URI, timestampSeconds: Long): ByteArray {
        val grabber = FFmpegFrameGrabber(source.toString())
        val converter = Java2DFrameConverter()

        try {
            grabber.start()
            grabber.timestamp = timestampSeconds * MICROSECONDS_PER_SECOND
            val frame = grabber.grabImage()
                ?: throw IllegalStateException("Video does not contain a decodable frame")
            val sourceImage = converter.convert(frame)
                ?: throw IllegalStateException("Video frame could not be converted")
            val preview = scaleAndCrop(sourceImage)

            return ByteArrayOutputStream().use { output ->
                check(ImageIO.write(preview, IMAGE_FORMAT, output)) {
                    "JPEG encoder is not available"
                }
                output.toByteArray()
            }
        } finally {
            runCatching { grabber.close() }
            runCatching { converter.close() }
        }
    }

    private fun scaleAndCrop(source: BufferedImage): BufferedImage {
        val scale = max(
            PREVIEW_WIDTH.toDouble() / source.width,
            PREVIEW_HEIGHT.toDouble() / source.height
        )
        val scaledWidth = (source.width * scale).toInt()
        val scaledHeight = (source.height * scale).toInt()
        val offsetX = (PREVIEW_WIDTH - scaledWidth) / 2
        val offsetY = (PREVIEW_HEIGHT - scaledHeight) / 2
        val preview = BufferedImage(PREVIEW_WIDTH, PREVIEW_HEIGHT, BufferedImage.TYPE_3BYTE_BGR)

        preview.createGraphics().use { graphics ->
            graphics.color = Color.BLACK
            graphics.fillRect(0, 0, PREVIEW_WIDTH, PREVIEW_HEIGHT)
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            graphics.drawImage(source, offsetX, offsetY, scaledWidth, scaledHeight, null)
        }

        return preview
    }

    private fun java.awt.Graphics2D.use(action: (java.awt.Graphics2D) -> Unit) {
        try {
            action(this)
        } finally {
            dispose()
        }
    }

    private companion object {
        const val PREVIEW_WIDTH = 640
        const val PREVIEW_HEIGHT = 360
        const val MICROSECONDS_PER_SECOND = 1_000_000L
        const val IMAGE_FORMAT = "jpg"
    }
}
