package com.points.velurebackend.actor.internal.domain.models

import com.points.velurebackend.video.VideoCatalogItem
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

internal data class ActorDetails(
    val id: UUID,
    val fullName: String,
    val birthYear: Int,
    val birthDate: LocalDate?,
    val country: String,
    val biography: String,
    val avatarUrl: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val films: List<VideoCatalogItem>,
)
