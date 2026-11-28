package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorListItemResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorBirthInfoResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorFilmographyResponse
import com.points.velurebackend.actor.internal.domain.models.ActorDetails
import com.points.velurebackend.actor.internal.domain.models.ActorBirthInfo
import com.points.velurebackend.actor.internal.domain.models.ActorFilmography
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset

internal fun ActorDetails.toResponse() = ActorResponse(
    id = id,
    fullName = fullName,
    birthInfo = birthInfo.toResponse(),
    biography = biography,
    avatarUrl = avatarUrl?.let { url -> java.net.URI.create(url) },
    filmography = filmography.toResponse(),
    createdAt = createdAt.atOffset(ZoneOffset.UTC),
    updatedAt = updatedAt.atOffset(ZoneOffset.UTC),
)

internal fun ActorDetails.toListItemResponse() = ActorListItemResponse(
    id = id,
    name = fullName,
    avatarUrl = avatarUrl?.let { url -> java.net.URI.create(url) },
)

internal fun ActorBirthInfo.toResponse(): ActorBirthInfoResponse = ActorBirthInfoResponse(
    year = date?.year,
    date = date,
    age = date?.let { Period.between(it, LocalDate.now(ZoneOffset.UTC)).years },
    country = country,
    city = city,
)

internal fun ActorFilmography.toResponse() = ActorFilmographyResponse(
    filmsCount = filmsCount,
    startedYear = startedYear,
    endedYear = endedYear,
)
