package com.points.velurebackend.actor.internal.domain.models

import java.time.LocalDate
import java.util.UUID

internal data class ActorListItem(
    val id: UUID,
    val fullName: String,
    val birthYear: Int,
    val birthDate: LocalDate?,
    val country: String,
    val biography: String,
    val avatarUrl: String?,
    val filmsCount: Long,
)
