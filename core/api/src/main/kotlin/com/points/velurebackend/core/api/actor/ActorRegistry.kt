package com.points.velurebackend.core.api.actor

import java.util.UUID

interface ActorRegistry {
    fun findByVideoIds(videoIds: Collection<UUID>): Map<UUID, List<ActorSummary>>
}

data class ActorSummary(
    val id: UUID,
    val fullName: String,
    val avatarUrl: String?
)
