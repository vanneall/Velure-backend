package com.points.velurebackend.watchhistory.internal.data

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import java.io.Serializable
import java.util.UUID

@Embeddable
internal data class WatchHistoryId(
    @Column(name = "user_id", nullable = false)
    var userId: UUID = UUID(0, 0),

    @Column(name = "video_id", nullable = false)
    var videoId: UUID = UUID(0, 0)
) : Serializable
