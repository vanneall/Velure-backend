package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.internal.domain.events.VideoProcessingRequested
import com.points.velurebackend.video.internal.domain.hls.HlsVideoGenerator
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.preview.VideoPreviewGenerator
import com.points.velurebackend.video.internal.domain.probe.VideoMetadataProbe
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import com.points.velurebackend.core.logging.Loggable
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import java.time.Instant
import kotlin.io.path.name

@Service
internal class VideoProcessingService(
    private val repository: VideoRepository,
    private val storage: VideoStorage,
    private val metadataProbe: VideoMetadataProbe,
    private val previewGenerator: VideoPreviewGenerator,
    private val hlsGenerator: HlsVideoGenerator
) : Loggable() {

    @Async("videoProcessingExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun process(event: VideoProcessingRequested) {
        logger.info { "Video processing started: video_id=${event.videoId}" }
        val video = repository.findById(event.videoId)
            ?.takeIf { it.status == VideoStatus.PROCESSING }
            ?: return
        val hlsPrefix = hlsPrefix(video.id.toString())

        try {
            val source = storage.createPlaybackUrl(video.objectKey).url
            val durationSeconds = metadataProbe.getDurationSeconds(source)
            val previewObjectKey = "previews/${video.id}/poster.jpg"
            val previewStatus = try {
                val preview = previewGenerator.generate(
                    source = source,
                    timestampSeconds = previewTimestamp(durationSeconds)
                )
                storage.putObject(previewObjectKey, PREVIEW_CONTENT_TYPE, preview)
                VideoPreviewStatus.READY
            } catch (exception: Exception) {
                logger.warn(exception) { "Preview generation failed: video_id=${video.id}" }
                VideoPreviewStatus.FAILED
            }

            val currentVideo = repository.findById(video.id)
                ?.takeIf { it.status == VideoStatus.PROCESSING }
                ?: return
            repository.save(
                currentVideo.copy(
                    durationSeconds = durationSeconds,
                    previewObjectKey = previewObjectKey.takeIf { previewStatus == VideoPreviewStatus.READY },
                    previewStatus = previewStatus,
                    updatedAt = Instant.now()
                )
            )

            val manifestObjectKey = hlsGenerator.generate(source).use { hlsPackage ->
                hlsPackage.artifacts
                    .filterNot { it == hlsPackage.manifest }
                    .forEach { artifact ->
                        storage.putObject(
                            objectKey = "$hlsPrefix${artifact.relativePath}",
                            contentType = artifact.contentType,
                            content = artifact.path
                        )
                    }
                storage.putObject(
                    objectKey = "$hlsPrefix${hlsPackage.manifest.relativePath}",
                    contentType = hlsPackage.manifest.contentType,
                    content = hlsPackage.manifest.path
                )
                "$hlsPrefix${hlsPackage.manifest.path.name}"
            }

            val latestVideo = repository.findById(video.id)
                ?.takeIf { it.status == VideoStatus.PROCESSING }
            if (latestVideo == null) {
                storage.deleteObjectsByPrefix(hlsPrefix)
                return
            }
            repository.save(
                latestVideo.copy(
                    hlsManifestObjectKey = manifestObjectKey,
                    status = VideoStatus.READY,
                    updatedAt = Instant.now()
                )
            )
            logger.info { "Video processing completed: video_id=${video.id}" }
        } catch (exception: Exception) {
            logger.error(exception) { "HLS processing failed: video_id=${video.id}" }
            runCatching { storage.deleteObjectsByPrefix(hlsPrefix) }
            repository.findById(video.id)
                ?.takeIf { it.status == VideoStatus.PROCESSING }
                ?.let { currentVideo ->
                    repository.save(
                        currentVideo.copy(
                            hlsManifestObjectKey = null,
                            status = VideoStatus.FAILED,
                            updatedAt = Instant.now()
                        )
                    )
                }
        }
    }

    private fun previewTimestamp(durationSeconds: Long): Long = when {
        durationSeconds <= 1 -> 0
        else -> (durationSeconds / 10).coerceIn(1, MAX_PREVIEW_TIMESTAMP_SECONDS)
    }

    private fun hlsPrefix(videoId: String) = "hls/$videoId/"

    private companion object {
        const val PREVIEW_CONTENT_TYPE = "image/jpeg"
        const val MAX_PREVIEW_TIMESTAMP_SECONDS = 10L
    }
}
