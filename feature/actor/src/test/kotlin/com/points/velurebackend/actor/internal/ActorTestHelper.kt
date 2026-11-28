package com.points.velurebackend.actor.internal

import com.points.velurebackend.actor.internal.data.entities.ActorEntity
import com.points.velurebackend.actor.internal.domain.models.ActorDetails
import com.points.velurebackend.actor.internal.domain.models.ActorInput
import com.points.velurebackend.actor.internal.domain.models.ActorBirthInput
import com.points.velurebackend.actor.internal.domain.models.ActorFilmographyInput
import com.points.velurebackend.actor.internal.domain.models.ActorListItem
import com.points.velurebackend.actor.internal.domain.models.ActorFilmography
import com.points.velurebackend.actor.internal.domain.models.ActorBirthInfo
import com.points.velurebackend.video.VideoCatalogItem
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

internal object ActorTestHelper {

    val actorId: UUID = UUID.randomUUID()

    fun actorEntity(
        id: UUID = actorId,
    ) = ActorEntity(
        id = id,
        fullName = "Keanu Reeves",
        birthDate = LocalDate.of(1964, 9, 2),
        birthCountry = "Canada",
        birthCity = null,
        biography = "Actor",
        avatarUrl = "https://example.com/avatar.jpg",
        createdAt = Instant.parse("2024-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2024-01-01T00:00:00Z"),
    )

    fun actorInput(
        videoIds: List<UUID> = emptyList(),
    ) = ActorInput(
        fullName = "Keanu Reeves",
        birthInfo = ActorBirthInput(date = LocalDate.of(1964, 9, 2), country = "Canada", city = null),
        filmography = ActorFilmographyInput(videoIds = videoIds, startedYear = null, endedYear = null),
        biography = "Actor",
        avatarUrl = "https://example.com/avatar.jpg",
    )

    fun videoItem(
        id: UUID,
        name: String = "The Matrix",
        releaseYear: Int = 1999,
    ) = VideoCatalogItem(
        id = id,
        name = name,
        description = "Movie",
        releaseYear = releaseYear,
        ageRating = 16,
        genres = listOf("Action"),
        tags = emptyList(),
        durationSeconds = 8160,
        previewUrl = URI.create("https://example.com/preview.mp4"),
        sizeBytes = 1024,
    )

    fun actorDetails(
        id: UUID = actorId,
        films: List<VideoCatalogItem> = emptyList(),
    ) = ActorDetails(
        id = id,
        fullName = "Keanu Reeves",
        birthInfo = ActorBirthInfo(
            date = LocalDate.of(1964, 9, 2),
            country = "Canada",
            city = null,
        ),
        biography = "Actor",
        avatarUrl = "https://example.com/avatar.jpg",
        createdAt = Instant.parse("2024-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2024-01-02T00:00:00Z"),
        filmography = ActorFilmography(
            filmsCount = films.size,
            startedYear = films.mapNotNull { film -> film.releaseYear }.minOrNull(),
            endedYear = films.mapNotNull { film -> film.releaseYear }.maxOrNull(),
        ),
    )

    fun actorListItem(
        id: UUID = actorId,
        filmography: ActorFilmography = ActorFilmography(
            filmsCount = 3,
            startedYear = 1999,
            endedYear = 2003,
        ),
    ) = ActorListItem(
        id = id,
        fullName = "Keanu Reeves",
        birthInfo = ActorBirthInfo(
            date = LocalDate.of(1964, 9, 2),
            country = "Canada",
            city = null,
        ),
        biography = "Actor",
        avatarUrl = "https://example.com/avatar.jpg",
        filmography = filmography,
    )
}
