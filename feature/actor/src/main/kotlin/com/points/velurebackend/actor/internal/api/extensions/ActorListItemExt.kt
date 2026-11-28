package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorListItemResponse
import com.points.velurebackend.actor.internal.domain.models.ActorListItem

internal fun ActorListItem.toResponse() = ActorListItemResponse(
    id = id,
    name = name,
    avatarUrl = avatarUrl?.let { url -> java.net.URI.create(url) },
)
