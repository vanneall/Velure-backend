package com.points.velurebackend.watchlater.internal.data

import jakarta.persistence.Column
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "user_watch_later")
internal class WatchLaterEntity(
    @EmbeddedId
    var id: WatchLaterId = WatchLaterId(),

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)
