package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.ActorTestHelper.actorDetails
import com.points.velurebackend.actor.internal.ActorTestHelper.actorId
import com.points.velurebackend.actor.internal.ActorTestHelper.actorInput
import com.points.velurebackend.actor.internal.ActorTestHelper.actorListItem
import com.points.velurebackend.actor.internal.data.repositories.ActorDatasource
import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.actor.internal.data.repositories.ActorVideoRepository
import com.points.velurebackend.actor.internal.domain.models.ActorListInput
import com.points.velurebackend.actor.internal.domain.models.ActorUpdateInput
import com.points.velurebackend.actor.internal.domain.models.ActorVideoListInput
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ActorServiceTest {

    private val actors = mockk<ActorRepository>()
    private val actorVideos = mockk<ActorVideoRepository>()
    private val actorDatasource = mockk<ActorDatasource>()
    private val service = ActorService(
        actors = actors,
        actorVideos = actorVideos,
        actorValidator = ActorValidator(),
        actorDatasource = actorDatasource,
    )

    @Test
    fun `get actor by id delegates to datasource`() {
        val expected = actorDetails()
        every { actorDatasource.getActorDetails(id = actorId) } returns expected

        assertEquals(expected, service.getActorDetailsById(actorId))
    }

    @Test
    fun `get actors by ids delegates to datasource`() {
        val ids = listOf(actorId, UUID.randomUUID())
        val expected = listOf(actorDetails(ids[0]), actorDetails(ids[1]))
        every { actorDatasource.getActorDetails(ids = ids) } returns expected

        assertEquals(expected, service.getActorDetailsByIds(ids))
    }

    @Test
    fun `get actor videos delegates filtering sorting and pagination to datasource`() = runBlocking {
        val actorVideos = listOf(
            com.points.velurebackend.actor.internal.domain.models.ActorVideoDetails(
                id = UUID.randomUUID(),
                title = "The Matrix",
                rating = 4.5,
                releaseYear = 1999,
                previewUrl = null,
            ),
        )
        every { actorDatasource.findActorVideos(actorId, "matrix", 1, 0) } returns actorVideos

        val result = service.getActorVideos(
            ActorVideoListInput(actorId = actorId, limit = 1, offset = 0, query = " Matrix ")
        )

        assertEquals(actorVideos, result)
        verify { actorDatasource.findActorVideos(actorId, "matrix", 1, 0) }
    }

    @Test
    fun `create validates videos then delegates persistence`() {
        val input = actorInput()
        val expected = actorDetails()
        every { actorDatasource.ensureAllVideosExist(input.filmography.videoIds) } returns Unit
        every { actorDatasource.createActor(input) } returns expected

        assertEquals(expected, service.createActor(input))

        verify { actorDatasource.ensureAllVideosExist(input.filmography.videoIds) }
        verify { actorDatasource.createActor(input) }
    }

    @Test
    fun `update validates videos then delegates persistence`() {
        val input = ActorUpdateInput(id = actorId, actor = actorInput())
        val expected = actorDetails()
        every { actorDatasource.ensureAllVideosExist(input.actor.filmography.videoIds) } returns Unit
        every { actorDatasource.updateActor(input) } returns expected

        assertEquals(expected, service.updateActor(input))

        verify { actorDatasource.ensureAllVideosExist(input.actor.filmography.videoIds) }
        verify { actorDatasource.updateActor(input) }
    }

    @Test
    fun `list validates input and delegates to datasource`() {
        val input = ActorListInput(
            page = 1,
            size = 12,
            query = "  Keanu  ",
            bornAfter = LocalDate.parse("1960-01-01"),
            bornBefore = LocalDate.parse("1970-12-31"),
        )
        val expected = listOf(actorListItem())
        every {
            actorDatasource.getActorsDetailsByQuery(
                query = "keanu",
                pageable = any(),
                bornAfter = input.bornAfter,
                bornBefore = input.bornBefore,
            )
        } returns expected

        assertEquals(expected, service.getActorDetails(input))
    }

    @Test
    fun `list rejects invalid page`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            service.getActorDetails(ActorListInput(page = -1, size = 10, query = null))
        }

        assertEquals("Page must be non-negative and size must be between 1 and 100", exception.message)
    }

    @Test
    fun `list rejects invalid size`() {
        assertFailsWith<IllegalArgumentException> {
            service.getActorDetails(ActorListInput(page = 0, size = 101, query = null))
        }
    }

    @Test
    fun `list rejects overly long query`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            service.getActorDetails(ActorListInput(page = 0, size = 10, query = "a".repeat(256)))
        }

        assertEquals("Search query is too long", exception.message)
    }

    @Test
    fun `list rejects inverted birth date range`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            service.getActorDetails(
                ActorListInput(
                    page = 0,
                    size = 10,
                    query = null,
                    bornAfter = LocalDate.parse("1970-01-01"),
                    bornBefore = LocalDate.parse("1960-01-01"),
                )
            )
        }

        assertEquals("Birth date range is invalid", exception.message)
    }

    @Test
    fun `delete one actor delegates to datasource`() {
        every { actorDatasource.deleteActorById(actorId) } returns Unit

        service.deleteActorById(actorId)

        verify { actorDatasource.deleteActorById(actorId) }
    }

    @Test
    fun `delete actors by ids delegates to datasource`() {
        val ids = listOf(actorId, UUID.randomUUID())
        every { actorDatasource.deleteActorsByIds(ids) } returns Unit

        service.deleteActorsByIds(ids)

        verify { actorDatasource.deleteActorsByIds(ids) }
    }
}
