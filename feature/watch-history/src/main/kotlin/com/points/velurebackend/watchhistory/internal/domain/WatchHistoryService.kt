package com.points.velurebackend.watchhistory.internal.domain

import com.points.velurebackend.core.api.watchhistory.WatchHistoryRegistry
import com.points.velurebackend.core.api.watchhistory.WatchHistoryStatistics
import com.points.velurebackend.core.api.watchhistory.WatchProgress
import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.watchhistory.internal.data.WatchHistoryEntity
import com.points.velurebackend.watchhistory.internal.data.WatchHistoryId
import com.points.velurebackend.watchhistory.internal.data.WatchHistoryRepository
import com.points.velurebackend.watchhistory.internal.errors.WatchHistoryVideoNotFoundException
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Locale
import java.util.UUID

@Service
internal class WatchHistoryService(
    private val repository: WatchHistoryRepository,
    private val videos: VideoCatalog,
    private val validator: WatchHistoryValidator,
) : WatchHistoryRegistry, Loggable() {

    @Transactional
    fun update(userId: UUID, videoId: UUID, requestedPositionSeconds: Long): WatchProgress {
        validator.validatePosition(requestedPositionSeconds)

        if (requestedPositionSeconds == 0L) {
            repository.findById(WatchHistoryId(userId, videoId)).orElse(null)?.let {
                return it.toProgress()
            }
        }

        val video = videos.findByIds(listOf(videoId)).singleOrNull()
            ?: throw WatchHistoryVideoNotFoundException()
        val duration = video.durationSeconds?.takeIf { it > 0 }
        val position = duration?.let { requestedPositionSeconds.coerceAtMost(it) }
            ?: requestedPositionSeconds
        val completed = duration?.let { position >= completionThreshold(it) } ?: false

        repository.upsert(userId, videoId, position, completed)
        val progress = repository.findById(WatchHistoryId(userId, videoId))
            .orElseThrow { IllegalStateException("Watch progress was missing after upsert") }
            .toProgress()
        logger.debug { "Watch progress updated: user_id=$userId, video_id=$videoId, position_seconds=$position, completed=$completed" }
        return progress
    }

    @Transactional
    fun remove(userId: UUID, videoId: UUID) {
        repository.remove(userId, videoId)
        logger.info { "Watch history entry removed: user_id=$userId, video_id=$videoId" }
    }

    @Transactional
    fun clear(userId: UUID) {
        repository.clear(userId)
        logger.info { "Watch history cleared: user_id=$userId" }
    }

    @Transactional(readOnly = true)
    fun getVideos(
        userId: UUID,
        limit: Int,
        offset: Int,
        query: String?,
        genre: String?
    ): List<WatchHistoryItem> {
        val normalizedQuery = normalize(query)
        val normalizedGenre = normalize(genre)
        validator.validateFilters(limit, normalizedQuery, normalizedGenre)
        if (offset < 0 || limit <= 0) return emptyList()

        val pageable = OffsetLimitPageable(offset = offset, limit = limit)
        val videoIdSlice: Slice<UUID> = when {
            normalizedQuery != null && normalizedGenre != null ->
                repository.searchVideoIdsByGenre(userId, normalizedQuery, normalizedGenre, pageable)
            normalizedQuery != null -> repository.searchVideoIds(userId, normalizedQuery, pageable)
            normalizedGenre != null -> repository.findVideoIdsByGenre(userId, normalizedGenre, pageable)
            else -> repository.findVideoIds(userId, pageable)
        }
        val videoIds = videoIdSlice.content
        val progress = findProgress(userId, videoIds)
        val items = videos.findByIds(videoIds).mapNotNull { video ->
            progress[video.id]?.let { WatchHistoryItem(video, it) }
        }
        logger.debug { "Watch history listed: user_id=$userId, limit=$limit, offset=$offset, result_count=${items.size}" }
        return items
    }

    @Transactional(readOnly = true)
    fun getContinueVideos(userId: UUID, limit: Int, offset: Int): List<WatchHistoryItem> {
        validator.validateFilters(limit)
        if (offset < 0 || limit <= 0) return emptyList()

        val videoIds = repository.findContinueVideoIds(userId, OffsetLimitPageable(offset, limit)).content
        val progress = findProgress(userId, videoIds)
        val videosById = videos.findByIds(videoIds).associateBy(VideoCatalogItem::id)
        return videoIds.mapNotNull { videoId ->
            val video = videosById[videoId]
            val watchProgress = progress[videoId]
            if (video != null && watchProgress != null) WatchHistoryItem(video, watchProgress) else null
        }
    }

    @Transactional(readOnly = true)
    override fun findProgress(userId: UUID, videoIds: Collection<UUID>): Map<UUID, WatchProgress> {
        if (videoIds.isEmpty()) return emptyMap()

        val progress = repository.findProgress(userId, videoIds).associate { it.id.videoId to it.toProgress() }
        logger.debug { "Watch progress loaded: user_id=$userId, videos_count=${videoIds.size}, result_count=${progress.size}" }
        return progress
    }

    @Transactional(readOnly = true)
    override fun getStatistics(userId: UUID): WatchHistoryStatistics {
        val statistics = repository.getStatistics(userId = userId)
        return WatchHistoryStatistics(
            completedVideosCount = statistics.completedVideosCount,
            watchedSeconds = statistics.watchedSeconds,
        )
    }

    private fun WatchHistoryEntity.toProgress() =
        WatchProgress(positionSeconds, completed, updatedAt)

    private fun completionThreshold(durationSeconds: Long): Long =
        (durationSeconds * COMPLETION_PERCENT + 99) / 100

    private fun normalize(value: String?): String? = value
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.takeIf(String::isNotEmpty)

    private companion object {
        const val COMPLETION_PERCENT = 98L
    }
}

private data class OffsetLimitPageable(
    private val offset: Int,
    private val limit: Int,
    private val sort: Sort = Sort.unsorted()
) : Pageable {
    override fun getPageNumber(): Int = offset / limit
    override fun getPageSize(): Int = limit
    override fun getOffset(): Long = offset.toLong()
    override fun getSort(): Sort = sort
    override fun next(): Pageable = OffsetLimitPageable(offset + limit, limit, sort)
    override fun previousOrFirst(): Pageable = if (hasPrevious()) OffsetLimitPageable(offset - limit, limit, sort) else first()
    override fun first(): Pageable = OffsetLimitPageable(0, limit, sort)
    override fun withPage(pageNumber: Int): Pageable = OffsetLimitPageable(pageNumber * limit, limit, sort)
    override fun hasPrevious(): Boolean = offset > 0
}

internal data class WatchHistoryItem(
    val video: VideoCatalogItem,
    val progress: WatchProgress
)
