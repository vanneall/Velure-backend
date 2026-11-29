package com.points.velurebackend.actor.internal.domain.models

import java.net.URI
import java.util.UUID

internal data class ActorVideoDetails(
    val id: UUID,
    val title: String,
    val rating: Double?,
    val releaseYear: Int,
    val previewUrl: URI?,
    val filmCoverUrl: URI? = null,
)
