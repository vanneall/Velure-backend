package com.points.velurebackend.actor.internal.domain.models

import java.util.UUID

internal data class ActorVideoListInput(
    val actorId: UUID,
    val limit: Int,
    val offset: Int,
    val query: String,
)
