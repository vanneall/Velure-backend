package com.points.velurebackend.actor.internal.domain.models

import java.util.UUID

internal data class ActorUpdateInput(
    val id: UUID,
    val actor: ActorInput,
)
