package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorVideoQuery
import com.points.velurebackend.actor.internal.domain.models.ActorVideoListInput
import com.points.velurebackend.core.pagination.OffsetPagination
import java.util.UUID

internal fun ActorVideoQuery.toInput(actorId: UUID) = ActorVideoListInput(
    actorId = actorId,
    pagination = OffsetPagination.build(limit, offset),
    query = query.orEmpty(),
)
