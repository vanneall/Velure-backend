package com.points.velurebackend.actor.internal.domain.models

import java.time.LocalDate
import java.util.UUID

internal data class ActorInput(
    val fullName: String,
    val birthInfo: ActorBirthInput,
    val filmography: ActorFilmographyInput,
    val biography: String,
    val avatarUrl: String?,
)

internal data class ActorBirthInput(
    val date: LocalDate,
    val country: String?,
    val city: String?,
)

internal data class ActorFilmographyInput(
    val videoIds: List<UUID>,
    val startedYear: Int?,
    val endedYear: Int?,
)
