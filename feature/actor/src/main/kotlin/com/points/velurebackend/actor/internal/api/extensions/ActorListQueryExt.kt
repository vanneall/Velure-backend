package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorListQuery
import com.points.velurebackend.actor.internal.domain.models.ActorListInput
import com.points.velurebackend.core.pagination.OffsetPagination

internal fun ActorListQuery.toInput() = ActorListInput(
    pagination = OffsetPagination.build(limit, offset),
    query = query,
    bornAfter = bornAfter,
    bornBefore = bornBefore,
)
