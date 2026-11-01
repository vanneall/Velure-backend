package com.points.velurebackend.actor.internal.data.repositories

import java.util.UUID

internal interface ActorVideoCount {
    val actorId: UUID
    val count: Long
}
