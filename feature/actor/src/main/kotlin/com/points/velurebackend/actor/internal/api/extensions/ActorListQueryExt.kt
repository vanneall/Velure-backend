package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorListQuery
import com.points.velurebackend.actor.internal.domain.models.ActorListInput

internal fun ActorListQuery.toInput() = ActorListInput(
    page = page,
    size = propertySize,
    query = query,
    bornAfter = bornAfter,
    bornBefore = bornBefore,
)
