package com.points.velurebackend.actor.internal.data.entityextensions

import com.points.velurebackend.actor.internal.ActorTestHelper.actorEntity
import com.points.velurebackend.actor.internal.ActorTestHelper.actorInput
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class ActorEntityExtensionsTest {

    @Test
    fun `input is mapped to entity`() {
        val id = UUID.randomUUID()
        val now = Instant.parse("2025-01-01T00:00:00Z")
        val input = actorInput().copy(
            filmography = actorInput().filmography.copy(startedYear = 1985, endedYear = 2020),
        )

        val entity = input.toEntity(id = id, now = now)

        assertEquals(id, entity.id)
        assertEquals(input.fullName, entity.fullName)
        assertEquals(input.birthInfo.date.year, entity.birthYear)
        assertEquals(input.birthInfo.date, entity.birthDate)
        assertEquals(input.birthInfo.country, entity.birthCountry)
        assertEquals(input.birthInfo.city, entity.birthCity)
        assertEquals(input.filmography.startedYear, entity.filmographyStartedYear)
        assertEquals(input.filmography.endedYear, entity.filmographyEndedYear)
        assertEquals(input.biography, entity.biography)
        assertEquals(input.avatarUrl, entity.avatarUrl)
        assertEquals(now, entity.createdAt)
        assertEquals(now, entity.updatedAt)
    }

    @Test
    fun `entity is updated from input without changing creation data`() {
        val createdAt = Instant.parse("2024-01-01T00:00:00Z")
        val entity = actorEntity().apply {
            this.createdAt = createdAt
        }
        val input = actorInput().copy(
            fullName = "Updated Actor",
            birthInfo = actorInput().birthInfo.copy(date = LocalDate.of(1965, 1, 1), country = "USA", city = "New York"),
            filmography = actorInput().filmography.copy(startedYear = 1980, endedYear = 2010),
            biography = "Updated biography",
            avatarUrl = null,
        )
        val now = Instant.parse("2025-01-01T00:00:00Z")

        entity.updateFrom(input = input, now = now)

        assertEquals(input.fullName, entity.fullName)
        assertEquals(input.birthInfo.date.year, entity.birthYear)
        assertEquals(input.birthInfo.date, entity.birthDate)
        assertEquals(input.birthInfo.country, entity.birthCountry)
        assertEquals(input.birthInfo.city, entity.birthCity)
        assertEquals(input.filmography.startedYear, entity.filmographyStartedYear)
        assertEquals(input.filmography.endedYear, entity.filmographyEndedYear)
        assertEquals(input.biography, entity.biography)
        assertEquals(input.avatarUrl, entity.avatarUrl)
        assertEquals(createdAt, entity.createdAt)
        assertEquals(now, entity.updatedAt)
    }
}
