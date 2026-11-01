package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorFilmResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorResponse
import com.points.velurebackend.actor.internal.domain.models.ActorDetails
import java.time.ZoneOffset

internal fun ActorDetails.toResponse() = ActorResponse(
    id = id,
    fullName = fullName,
    birthYear = birthYear,
    birthDate = birthDate,
    country = country,
    biography = biography,
    avatarUrl = avatarUrl?.let { url -> java.net.URI.create(url) },
    films = films.map { film ->
        ActorFilmResponse(
            id = film.id,
            title = film.name,
            releaseYear = film.releaseYear,
            genres = film.genres,
            previewUrl = film.previewUrl,
        )
    },
    createdAt = createdAt.atOffset(ZoneOffset.UTC),
    updatedAt = updatedAt.atOffset(ZoneOffset.UTC),
)
