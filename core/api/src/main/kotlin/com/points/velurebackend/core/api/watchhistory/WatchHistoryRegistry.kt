package com.points.velurebackend.core.api.watchhistory

import java.time.Instant
import java.util.UUID

interface WatchHistoryRegistry {

    fun findProgress(userId: UUID, videoIds: Collection<UUID>): Map<UUID, WatchProgress>

    fun getStatistics(userId: UUID): WatchHistoryStatistics
}

data class WatchProgress(
    val positionSeconds: Long,
    val completed: Boolean,
    val updatedAt: Instant
)

data class WatchHistoryStatistics(
    val completedVideosCount: Long,
    val watchedSeconds: Long,
)
