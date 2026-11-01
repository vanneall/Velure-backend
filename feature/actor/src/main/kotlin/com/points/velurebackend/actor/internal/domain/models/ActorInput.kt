package com.points.velurebackend.actor.internal.domain.models

import java.time.LocalDate
import java.util.UUID

internal data class ActorInput(
    val fullName: String,
    val birthYear: Int,
    val country: String,
    val biography: String,
    val avatarUrl: String?,
    val videoIds: List<UUID>,
    val birthDate: LocalDate? = null
)
