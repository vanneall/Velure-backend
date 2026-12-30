package com.points.velurebackend.actor.internal.data

import com.points.velurebackend.actor.internal.ActorTestHelper.actorId
import com.points.velurebackend.actor.internal.ActorTestHelper.actorInput
import com.points.velurebackend.actor.internal.assertActorError
import com.points.velurebackend.actor.internal.data.repositories.ActorDatasource
import com.points.velurebackend.actor.internal.data.repositories.ActorInfoDetailsProjection
import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.actor.internal.domain.models.ActorUpdateInput
import com.points.velurebackend.actor.internal.errors.ActorErrorCode
import com.points.velurebackend.actor.internal.errors.ActorNotFoundException
import com.points.velurebackend.actor.internal.errors.ActorVideoNotFoundException
import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.video.VideoCatalog
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.Optional
import java.util.UUID
import kotlin.test.Test

class ActorDatasourceTest {
    private val actors = mockk<ActorRepository>()
    private val videos = mockk<VideoCatalog>()
    private val datasource = ActorDatasource(mockk(), actors, videos, mockk())

    @Test
    fun `list forwards exact offset and filters to repository`() {
        val pagination = OffsetPagination.build(limit = 20, offset = 35)
        val after = java.time.LocalDate.of(1960, 1, 1)
        val before = java.time.LocalDate.of(1970, 1, 1)
        every { actors.searchActorByQueryAndBirthDate("keanu", before, after, 20, 35) } returns emptyList()

        datasource.getActorsDetailsByQuery("keanu", pagination, after, before)

        verify { actors.searchActorByQueryAndBirthDate("keanu", before, after, 20, 35) }
    }

    @Test
    fun `get reports the missing actor id`() {
        every { actors.getActorDetailsProjectionById(actorId) } returns null

        assertMissingActor { datasource.getActorDetails(actorId) }
    }

    @Test
    fun `batch get reports the first missing actor id`() {
        val existing = mockk<ActorInfoDetailsProjection>()
        val ids = listOf(actorId, UUID.randomUUID(), UUID.randomUUID())
        every { existing.id } returns ids.last()
        every { actors.findActorDetailsByIds(ids) } returns listOf(existing)

        assertMissingActor { datasource.getActorDetails(ids) }
    }

    @Test
    fun `filmography forwards the normalized limit and exact offset to the repository`() {
        val pagination = OffsetPagination.build(limit = 500, offset = 35, maxLimit = 50)
        every { actors.existsById(actorId) } returns true
        every { actors.findActorVideos(actorId, "matrix", 50, 35) } returns emptyList()

        datasource.findActorVideos(actorId, "matrix", pagination)

        verify(exactly = 1) { actors.findActorVideos(actorId, "matrix", 50, 35) }
    }

    @Test
    fun `filmography lookup stops when the actor is missing`() {
        every { actors.existsById(actorId) } returns false

        assertMissingActor { datasource.findActorVideos(actorId, "", OffsetPagination.build(10, 0)) }

        verify(exactly = 0) { actors.findActorVideos(any(), any(), any(), any()) }
    }

    @Test
    fun `updating a missing actor reports actor not found`() {
        every { actors.findById(actorId) } returns Optional.empty()

        assertMissingActor { datasource.updateActor(ActorUpdateInput(actorId, actorInput())) }

        verify(exactly = 0) { actors.save(any()) }
    }

    @Test
    fun `delete stops when the actor is missing`() {
        every { actors.existsById(actorId) } returns false

        assertMissingActor { datasource.deleteActorById(actorId) }

        verify(exactly = 0) { actors.deleteById(any()) }
    }

    @Test
    fun `batch delete reports the missing id without deleting existing actors`() {
        val existingId = UUID.randomUUID()
        val ids = listOf(existingId, actorId)
        every { actors.findExistingIds(ids) } returns setOf(existingId)

        assertMissingActor { datasource.deleteActorsByIds(ids) }

        verify(exactly = 0) { actors.deleteAllByIdInBatch(any()) }
    }

    @Test
    fun `missing filmography video has a distinct actor error code`() {
        val existingId = UUID.randomUUID()
        val missingId = UUID.randomUUID()
        val videoIds = setOf(existingId, missingId)
        every { videos.findExistingIds(videoIds) } returns setOf(existingId)

        assertActorError<ActorVideoNotFoundException>(
            ActorErrorCode.VIDEO_NOT_FOUND,
            "Video with id=$missingId was not found",
        ) {
            datasource.ensureAllVideosExist(videoIds)
        }
    }

    private fun assertMissingActor(block: () -> Unit) {
        assertActorError<ActorNotFoundException>(
            ActorErrorCode.NOT_FOUND,
            "Actor with id=$actorId was not found",
            block,
        )
    }
}
