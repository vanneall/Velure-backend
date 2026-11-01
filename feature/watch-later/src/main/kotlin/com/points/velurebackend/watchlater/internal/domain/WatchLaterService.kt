package com.points.velurebackend.watchlater.internal.domain

import com.points.velurebackend.core.api.watchlater.WatchLaterRegistry
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.watchlater.internal.data.WatchLaterRepository
import com.points.velurebackend.core.logging.Loggable
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Locale
import java.util.UUID

@Service
internal class WatchLaterService(
    private val repository: WatchLaterRepository,
    private val videos: VideoCatalog
) : WatchLaterRegistry, Loggable() {

    @Transactional
    fun add(userId: UUID, videoId: UUID) {
        if (!videos.exists(videoId)) {
            throw WatchLaterException(WatchLaterErrorCode.VIDEO_NOT_FOUND, "Video was not found")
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
        validatePage(page, size)
        val normalizedQuery = normalize(query)
        val normalizedGenre = normalize(genre)

        if (normalizedQuery != null && normalizedQuery.length > MAX_QUERY_LENGTH) {
            throw WatchLaterException(WatchLaterErrorCode.INVALID_REQUEST, "Search query is too long")
        }
        if (normalizedGenre != null && normalizedGenre.length > MAX_GENRE_LENGTH) {
            throw WatchLaterException(WatchLaterErrorCode.INVALID_REQUEST, "Genre is too long")
        }

        val pageable = PageRequest.of(page, size)
        val videoIds = when {
            normalizedQuery != null && normalizedGenre != null ->
                repository.searchVideoIdsByGenre(userId, normalizedQuery, normalizedGenre, pageable)
            normalizedQuery != null -> repository.searchVideoIds(userId, normalizedQuery, pageable)
            normalizedGenre != null -> repository.findVideoIdsByGenre(userId, normalizedGenre, pageable)
            else -> repository.findVideoIds(userId, pageable)
        }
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

    private fun validatePage(page: Int, size: Int) {
        if (page < 0 || size !in 1..MAX_PAGE_SIZE) {
            throw WatchLaterException(
                WatchLaterErrorCode.INVALID_REQUEST,
                "Page must be non-negative and size must be between 1 and $MAX_PAGE_SIZE"
            )
        }
    }

    private fun normalize(value: String?): String? = value
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.takeIf(String::isNotEmpty)

    private companion object {
        const val MAX_PAGE_SIZE = 100
        const val MAX_QUERY_LENGTH = 255
        const val MAX_GENRE_LENGTH = 100
    }
}
