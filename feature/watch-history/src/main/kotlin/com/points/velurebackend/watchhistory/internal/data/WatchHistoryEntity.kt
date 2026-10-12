package com.points.velurebackend.watchhistory.internal.data

import jakarta.persistence.Column
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "user_watch_history")
internal class WatchHistoryEntity(
    @EmbeddedId
    var id: WatchHistoryId = WatchHistoryId(),

    @Column(name = "position_seconds", nullable = false)
    var positionSeconds: Long = 0,

    @Column(name = "completed", nullable = false)
    var completed: Boolean = false,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),

    @Column(name = "completed_at")
    var completedAt: Instant? = null
)
