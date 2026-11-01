package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorRequest
import com.points.velurebackend.actor.internal.domain.models.ActorInput

internal fun ActorRequest.toInput() = ActorInput(
    fullName = fullName,
    birthYear = birthYear,
    country = country,
    biography = biography,
    avatarUrl = avatarUrl?.toString(),
    videoIds = videoIds.toList(),
    birthDate = birthDate,
)
