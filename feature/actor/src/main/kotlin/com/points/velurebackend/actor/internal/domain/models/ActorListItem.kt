package com.points.velurebackend.actor.internal.domain.models

import java.util.UUID

internal data class ActorListItem(
    val id: UUID,
    val fullName: String,
    val birthInfo: ActorBirthInfo,
    val biography: String,
    val avatarUrl: String?,
    val filmography: ActorFilmography,
)
