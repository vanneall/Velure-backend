package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorListItemResponse
import com.points.velurebackend.actor.internal.domain.models.ActorListItem

internal fun ActorListItem.toResponse() = ActorListItemResponse(
    id = id,
    fullName = fullName,
    birthYear = birthYear,
    birthDate = birthDate,
    country = country,
    biography = biography,
    avatarUrl = avatarUrl?.let { url -> java.net.URI.create(url) },
    filmsCount = filmsCount.toInt(),
)
