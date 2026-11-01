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
        val input = actorInput()

        val entity = input.toEntity(id = id, now = now)

        assertEquals(id, entity.id)
        assertEquals(input.fullName, entity.fullName)
        assertEquals(input.birthYear, entity.birthYear)
        assertEquals(input.birthDate, entity.birthDate)
        assertEquals(input.country, entity.country)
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
            birthYear = 1965,
            birthDate = LocalDate.of(1965, 1, 1),
            country = "USA",
            biography = "Updated biography",
            avatarUrl = null,
        )
        val now = Instant.parse("2025-01-01T00:00:00Z")

        entity.updateFrom(input = input, now = now)

        assertEquals(input.fullName, entity.fullName)
        assertEquals(input.birthYear, entity.birthYear)
        assertEquals(input.birthDate, entity.birthDate)
        assertEquals(input.country, entity.country)
        assertEquals(input.biography, entity.biography)
        assertEquals(input.avatarUrl, entity.avatarUrl)
        assertEquals(createdAt, entity.createdAt)
        assertEquals(now, entity.updatedAt)
    }
}
