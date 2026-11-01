package com.points.velurebackend.actor.internal.data.entityextensions

import com.points.velurebackend.actor.internal.data.entities.ActorEntity
import com.points.velurebackend.actor.internal.domain.models.ActorInput
import java.time.Instant
import java.util.UUID

internal fun ActorInput.toEntity(id: UUID, now: Instant) = ActorEntity(
    id = id,
    fullName = fullName,
    birthYear = birthYear,
    birthDate = birthDate,
    country = country,
    biography = biography,
    avatarUrl = avatarUrl,
    createdAt = now,
    updatedAt = now,
)

internal fun ActorEntity.updateFrom(
    input: ActorInput,
    now: Instant,
) {
    fullName = input.fullName
    birthYear = input.birthYear
    birthDate = input.birthDate
    country = input.country
    biography = input.biography
    avatarUrl = input.avatarUrl
    updatedAt = now
}
