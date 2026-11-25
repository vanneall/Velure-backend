package com.points.velurebackend.actor.internal.domain.models

import com.points.velurebackend.video.VideoCatalogItem
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

internal data class ActorDetails(
    val id: UUID,
    val fullName: String,
    val birthInfo: ActorBirthInfo,
    val biography: String,
    val avatarUrl: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val filmography: ActorFilmography,
)

internal data class ActorBirthInfo(
    val year: Int,
    val date: LocalDate?,
    val country: String?,
    val city: String?,
)

internal data class ActorFilmography(
    val filmsCount: Int,
    val startedYear: Int?,
    val endedYear: Int?,
) {
    companion object {
        fun from(
            films: List<VideoCatalogItem>,
            startedYear: Int? = null,
            endedYear: Int? = null,
        ): ActorFilmography = ActorFilmography(
            filmsCount = films.size,
            startedYear = startedYear ?: films.minOfOrNull(VideoCatalogItem::releaseYear),
            endedYear = endedYear ?: films.maxOfOrNull(VideoCatalogItem::releaseYear),
        )
    }
}
