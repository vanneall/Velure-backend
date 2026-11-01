package com.points.velurebackend.actor.internal.data

import com.points.velurebackend.actor.internal.ActorTestHelper.actorEntity
import com.points.velurebackend.actor.internal.data.entities.ActorEntity
import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.core.db.findAllByIdInBatches
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JpaRepositoryExtensionsTest {

    private val actors = mockk<ActorRepository>()

    @Test
    fun `repository ids are loaded in batches`() {
        val ids = (1..1001).map { UUID.randomUUID() }
        every { actors.findAllById(any<Iterable<UUID>>()) } answers {
            firstArg<Iterable<UUID>>().map { id -> actorEntity(id) }
        }

        val result = actors.findAllByIdInBatches(ids)

        assertEquals(ids, result.map(ActorEntity::id))
        verify(exactly = 3) { actors.findAllById(any<Iterable<UUID>>()) }
    }

    @Test
    fun `duplicate ids are loaded only once`() {
        val id = UUID.randomUUID()
        every { actors.findAllById(any<Iterable<UUID>>()) } returns listOf(actorEntity(id))

        val result = actors.findAllByIdInBatches(listOf(id, id))

        assertEquals(listOf(id), result.map(ActorEntity::id))
        verify(exactly = 1) { actors.findAllById(any<Iterable<UUID>>()) }
    }

    @Test
    fun `non-positive batch size is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            actors.findAllByIdInBatches(emptyList(), batchSize = 0)
        }

        assertEquals("Batch size must be greater than zero", exception.message)
    }
}
