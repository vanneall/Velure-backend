package com.points.velurebackend.actor.internal.data.entityextensions

import com.points.velurebackend.actor.internal.data.entities.ActorEntity
import com.points.velurebackend.actor.internal.domain.models.ActorInput
import java.time.Instant
import java.util.UUID

internal fun ActorInput.toEntity(id: UUID, time: Instant = Instant.now()) = ActorEntity(
    id = id,
    fullName = fullName,
    birthDate = birthInfo.date,
    birthCountry = birthInfo.country,
    birthCity = birthInfo.city,
    filmographyStartedYear = filmography.startedYear,
    filmographyEndedYear = filmography.endedYear,
    biography = biography,
    avatarUrl = avatarUrl,
    createdAt = time,
    updatedAt = time,
)

internal fun ActorEntity.updateFrom(
    input: ActorInput,
    now: Instant,
) {
    fullName = input.fullName
    birthDate = input.birthInfo.date
    birthCountry = input.birthInfo.country
    birthCity = input.birthInfo.city
    filmographyStartedYear = input.filmography.startedYear
    filmographyEndedYear = input.filmography.endedYear
    biography = input.biography
    avatarUrl = input.avatarUrl
    updatedAt = now
}
