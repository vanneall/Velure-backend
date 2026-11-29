package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
internal class VideoCatalogAdapter(
    private val videos: VideoService
) : VideoCatalog {

    @Transactional(readOnly = true)
    override fun exists(videoId: UUID): Boolean = videos.exists(videoId)

    @Transactional(readOnly = true)
    override fun findExistingIds(videoIds: Collection<UUID>): Set<UUID> = videos.findExistingIds(videoIds)

    @Transactional(readOnly = true)
    override fun findByIds(videoIds: List<UUID>): List<VideoCatalogItem> =
        videos.getVideosByIds(videoIds).map { video ->
            VideoCatalogItem(
                id = video.id,
                name = video.title,
                description = video.description,
                releaseYear = video.releaseYear,
                ageRating = video.ageRating,
                genres = video.genres,
                tags = video.tags,
                durationSeconds = video.durationSeconds,
                previewUrl = videos.createPreviewUrl(video)?.url,
                filmCoverUrl = video.filmCoverUrl?.let(java.net.URI::create),
                sizeBytes = video.sizeBytes
            )
        }

    override fun createPreviewUrl(previewObjectKey: String?) = videos.createPreviewUrl(previewObjectKey)?.url
}
