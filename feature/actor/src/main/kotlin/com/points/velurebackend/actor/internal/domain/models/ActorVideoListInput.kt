package com.points.velurebackend.actor.internal.domain.models

import com.points.velurebackend.core.pagination.OffsetPagination
import java.util.UUID

internal data class ActorVideoListInput(
    val actorId: UUID,
    val pagination: OffsetPagination,
    val query: String,
)
