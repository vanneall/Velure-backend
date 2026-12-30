package com.points.velurebackend.watchlater.internal.domain

import com.points.velurebackend.core.api.watchlater.WatchLaterRegistry
import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.watchlater.internal.data.WatchLaterRepository
import com.points.velurebackend.watchlater.internal.errors.WatchLaterVideoNotFoundException
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Locale
import java.util.UUID

@Service
internal class WatchLaterService(
    private val repository: WatchLaterRepository,
    private val videos: VideoCatalog,
    private val validator: WatchLaterValidator,
) : WatchLaterRegistry, Loggable() {

    @Transactional
    fun add(userId: UUID, videoId: UUID) {
        if (!videos.exists(videoId)) {
            throw WatchLaterVideoNotFoundException()
        }
        repository.add(userId, videoId)
        logger.info { "Video added to watch later: user_id=$userId, video_id=$videoId" }
    }

    @Transactional
    fun remove(userId: UUID, videoId: UUID) {
        repository.remove(userId, videoId)
        logger.info { "Video removed from watch later: user_id=$userId, video_id=$videoId" }
    }

    @Transactional
    fun clear(userId: UUID) {
        repository.clear(userId)
        logger.info { "Watch later cleared: user_id=$userId" }
    }

    @Transactional(readOnly = true)
    fun getVideos(
        userId: UUID,
        page: Int,
        size: Int,
        query: String?,
        genre: String?
    ): List<VideoCatalogItem> {
        val normalizedQuery = normalize(query)
        val normalizedGenre = normalize(genre)

        validator.validateFilters(size, normalizedQuery, normalizedGenre)
        if (page < 0 || size <= 0) return emptyList()

        val pageable = PageRequest.of(page, size)
        val videoIds = when {
            normalizedQuery != null && normalizedGenre != null ->
                repository.searchVideoIdsByGenre(userId, normalizedQuery, normalizedGenre, pageable)
            normalizedQuery != null -> repository.searchVideoIds(userId, normalizedQuery, pageable)
            normalizedGenre != null -> repository.findVideoIdsByGenre(userId, normalizedGenre, pageable)
            else -> repository.findVideoIds(userId, pageable)
        }
        if (videoIds.isEmpty()) return emptyList()
        val result = videos.findByIds(videoIds)
        logger.debug { "Watch later listed: user_id=$userId, page=$page, size=$size, result_count=${result.size}" }
        return result
    }

    @Transactional(readOnly = true)
    override fun findContainedVideoIds(userId: UUID, videoIds: Collection<UUID>): Set<UUID> {
        if (videoIds.isEmpty()) return emptySet()

        val containedIds = repository.findContainedVideoIds(userId, videoIds).toSet()
        logger.debug { "Watch later membership loaded: user_id=$userId, videos_count=${videoIds.size}, result_count=${containedIds.size}" }
        return containedIds
    }

    private fun normalize(value: String?): String? = value
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.takeIf(String::isNotEmpty)
}
