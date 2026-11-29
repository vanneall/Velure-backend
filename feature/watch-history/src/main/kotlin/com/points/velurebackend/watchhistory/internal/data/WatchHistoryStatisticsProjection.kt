package com.points.velurebackend.watchhistory.internal.data

internal interface WatchHistoryStatisticsProjection {
    val completedVideosCount: Long
    val watchedSeconds: Long
}
