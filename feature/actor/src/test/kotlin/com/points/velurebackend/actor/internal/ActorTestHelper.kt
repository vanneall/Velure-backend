package com.points.velurebackend.actor.internal

import com.points.velurebackend.actor.internal.data.entities.ActorEntity
import com.points.velurebackend.actor.internal.domain.models.ActorDetails
import com.points.velurebackend.actor.internal.domain.models.ActorInput
import com.points.velurebackend.actor.internal.domain.models.ActorListItem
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
        birthYear = 1964,
        birthDate = LocalDate.of(1964, 9, 2),
        country = "Canada",
        biography = "Actor",
        avatarUrl = "https://example.com/avatar.jpg",
        createdAt = Instant.parse("2024-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2024-01-01T00:00:00Z"),
    )

    fun actorInput(
        videoIds: List<UUID> = emptyList(),
    ) = ActorInput(
        fullName = "Keanu Reeves",
        birthYear = 1964,
        country = "Canada",
        biography = "Actor",
        avatarUrl = "https://example.com/avatar.jpg",
        videoIds = videoIds,
        birthDate = LocalDate.of(1964, 9, 2),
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
        birthYear = 1964,
        birthDate = LocalDate.of(1964, 9, 2),
        country = "Canada",
        biography = "Actor",
        avatarUrl = "https://example.com/avatar.jpg",
        createdAt = Instant.parse("2024-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2024-01-02T00:00:00Z"),
        films = films,
    )

    fun actorListItem(
        id: UUID = actorId,
        filmsCount: Long = 3,
    ) = ActorListItem(
        id = id,
        fullName = "Keanu Reeves",
        birthYear = 1964,
        birthDate = LocalDate.of(1964, 9, 2),
        country = "Canada",
        biography = "Actor",
        avatarUrl = "https://example.com/avatar.jpg",
        filmsCount = filmsCount,
    )
}
