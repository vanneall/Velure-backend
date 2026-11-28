package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorVideoQuery
import com.points.velurebackend.actor.internal.domain.models.ActorVideoListInput
import java.util.UUID

internal fun ActorVideoQuery.toInput(actorId: UUID) = ActorVideoListInput(
    actorId = actorId,
    limit = limit ?: DEFAULT_ACTOR_VIDEO_LIMIT,
    offset = offset ?: DEFAULT_ACTOR_VIDEO_OFFSET,
    query = query.orEmpty(),
)

private const val DEFAULT_ACTOR_VIDEO_LIMIT = 20
private const val DEFAULT_ACTOR_VIDEO_OFFSET = 0
