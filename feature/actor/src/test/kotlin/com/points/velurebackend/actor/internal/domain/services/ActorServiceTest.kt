package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.ActorTestHelper.actorDetails
import com.points.velurebackend.actor.internal.ActorTestHelper.actorId
import com.points.velurebackend.actor.internal.ActorTestHelper.actorInput
import com.points.velurebackend.actor.internal.ActorTestHelper.actorListItem
import com.points.velurebackend.actor.internal.assertActorError
import com.points.velurebackend.actor.internal.data.repositories.ActorDatasource
import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.actor.internal.data.repositories.ActorVideoRepository
import com.points.velurebackend.actor.internal.domain.models.ActorListInput
import com.points.velurebackend.actor.internal.domain.models.ActorUpdateInput
import com.points.velurebackend.actor.internal.domain.models.ActorVideoListInput
import com.points.velurebackend.actor.internal.errors.ActorErrorCode
import com.points.velurebackend.actor.internal.errors.ActorNotFoundException
import com.points.velurebackend.actor.internal.errors.ActorValidationException
import com.points.velurebackend.actor.internal.errors.ActorVideoNotFoundException
import io.mockk.Called
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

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
    @Test
    fun `list rejects negative page`() {
        assertInvalid(ActorErrorCode.INVALID_PAGINATION) {
            service.getActorDetails(ActorListInput(page = -1, size = 10, query = null))
        }
    }

    @Test
    fun `list rejects zero size`() {
        assertInvalid(ActorErrorCode.INVALID_PAGINATION) {
            service.getActorDetails(ActorListInput(page = 0, size = 0, query = null))
        }
    }

    @Test
    fun `list rejects oversized page`() {
        assertInvalid(ActorErrorCode.INVALID_PAGINATION) {
            service.getActorDetails(ActorListInput(page = 0, size = 101, query = null))
        }
    }

    @Test
    fun `list rejects overly long query`() {
        assertInvalid(ActorErrorCode.QUERY_TOO_LONG) {
            service.getActorDetails(ActorListInput(page = 0, size = 10, query = "a".repeat(256)))
        }
    }

    @Test
    fun `filmography rejects negative offset`() {
        assertInvalid(ActorErrorCode.INVALID_PAGINATION) {
            runBlocking {
                service.getActorVideos(ActorVideoListInput(actorId, limit = 10, offset = -1, query = ""))
            }
        }
    }

    @Test
    fun `filmography rejects zero limit`() {
        assertInvalid(ActorErrorCode.INVALID_PAGINATION) {
            runBlocking {
                service.getActorVideos(ActorVideoListInput(actorId, limit = 0, offset = 0, query = ""))
            }
        }
    }

    @Test
    fun `filmography rejects excessive limit`() {
        assertInvalid(ActorErrorCode.INVALID_PAGINATION) {
            runBlocking {
                service.getActorVideos(ActorVideoListInput(actorId, limit = 101, offset = 0, query = ""))
            }
        }
    }

    @Test
    fun `filmography rejects overly long query`() {
        assertInvalid(ActorErrorCode.QUERY_TOO_LONG) {
            runBlocking {
                service.getActorVideos(ActorVideoListInput(actorId, limit = 10, offset = 0, query = "a".repeat(256)))
            }
        }
    }

    @Test
    fun `list rejects inverted birth date range`() {
        assertInvalid(ActorErrorCode.INVALID_BIRTH_DATE_RANGE) {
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
    }

    @Test
    fun `create stops on validator failure before checking videos`() {
        val input = actorInput().copy(fullName = " ")

        assertInvalid(ActorErrorCode.INVALID_FULL_NAME) {
            service.createActor(input)
        }
    }

    @Test
    fun `create propagates missing video without saving`() {
        val videoId = UUID.randomUUID()
        val input = actorInput(videoIds = listOf(videoId))
        val error = ActorVideoNotFoundException("Video with id=$videoId was not found")
        every { actorDatasource.ensureAllVideosExist(input.filmography.videoIds) } throws error

        val actual = assertActorError<ActorVideoNotFoundException>(ActorErrorCode.VIDEO_NOT_FOUND, error.message) {
            service.createActor(input)
        }

        assertSame(error, actual)
        verify(exactly = 0) { actorDatasource.createActor(any()) }
    }

    @Test
    fun `update stops on validator failure before checking videos`() {
        val input = actorInput().copy(fullName = " ")

        assertInvalid(ActorErrorCode.INVALID_FULL_NAME) {
            service.updateActor(ActorUpdateInput(actorId, input))
        }
    }

    @Test
    fun `update propagates missing video without saving`() {
        val videoId = UUID.randomUUID()
        val input = actorInput(videoIds = listOf(videoId))
        val error = ActorVideoNotFoundException("Video with id=$videoId was not found")
        every { actorDatasource.ensureAllVideosExist(input.filmography.videoIds) } throws error

        val actual = assertActorError<ActorVideoNotFoundException>(ActorErrorCode.VIDEO_NOT_FOUND, error.message) {
            service.updateActor(ActorUpdateInput(actorId, input))
        }

        assertSame(error, actual)
        verify(exactly = 0) { actorDatasource.updateActor(any()) }
    }

    @Test
    fun `get propagates missing actor`() {
        val error = ActorNotFoundException("Actor with id=$actorId was not found")
        every { actorDatasource.getActorDetails(id = actorId) } throws error

        assertMissingActor(error) {
            service.getActorDetailsById(actorId)
        }
    }

    @Test
    fun `batch get propagates missing actor`() {
        val error = ActorNotFoundException("Actor with id=$actorId was not found")
        every { actorDatasource.getActorDetails(ids = listOf(actorId)) } throws error

        assertMissingActor(error) {
            service.getActorDetailsByIds(listOf(actorId))
        }
    }

    @Test
    fun `filmography propagates missing actor`() {
        val error = ActorNotFoundException("Actor with id=$actorId was not found")
        every { actorDatasource.findActorVideos(actorId, "", 10, 0) } throws error

        assertMissingActor(error) {
            runBlocking {
                service.getActorVideos(ActorVideoListInput(actorId, limit = 10, offset = 0, query = ""))
            }
        }
    }

    @Test
    fun `delete propagates missing actor`() {
        val error = ActorNotFoundException("Actor with id=$actorId was not found")
        every { actorDatasource.deleteActorById(actorId) } throws error

        assertMissingActor(error) {
            service.deleteActorById(actorId)
        }
    }

    @Test
    fun `batch delete propagates missing actor`() {
        val error = ActorNotFoundException("Actor with id=$actorId was not found")
        every { actorDatasource.deleteActorsByIds(listOf(actorId)) } throws error

        assertMissingActor(error) {
            service.deleteActorsByIds(listOf(actorId))
        }
    }

    @Test
    fun `update propagates missing actor`() {
        val input = ActorUpdateInput(actorId, actorInput())
        every { actorDatasource.ensureAllVideosExist(emptyList()) } returns Unit
        val error = ActorNotFoundException("Actor with id=$actorId was not found")
        every { actorDatasource.updateActor(input) } throws error

        assertMissingActor(error) {
            service.updateActor(input)
        }
    }

    private fun assertInvalid(code: ActorErrorCode, block: () -> Unit) {
        assertActorError<ActorValidationException>(code, block = block)
        verify { actorDatasource wasNot Called }
    }

    private fun assertMissingActor(error: ActorNotFoundException, block: () -> Unit) {
        val actual = assertActorError<ActorNotFoundException>(ActorErrorCode.NOT_FOUND, error.message, block)
        assertSame(error, actual)
    }
}
