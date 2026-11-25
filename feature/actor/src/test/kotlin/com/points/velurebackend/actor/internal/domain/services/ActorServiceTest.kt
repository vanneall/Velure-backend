package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.ActorTestHelper.actorEntity
import com.points.velurebackend.actor.internal.ActorTestHelper.actorId
import com.points.velurebackend.actor.internal.ActorTestHelper.actorInput
import com.points.velurebackend.actor.internal.ActorTestHelper.videoItem
import com.points.velurebackend.actor.internal.data.entities.ActorVideoEntity
import com.points.velurebackend.actor.internal.data.entities.ActorVideoId
import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.actor.internal.data.repositories.ActorVideoRepository
import com.points.velurebackend.actor.internal.domain.models.ActorListInput
import com.points.velurebackend.actor.internal.domain.models.ActorUpdateInput
import com.points.velurebackend.core.uuid.UuidGenerator
import com.points.velurebackend.video.VideoCatalog
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import java.time.LocalDate
import java.util.Optional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.SliceImpl

class ActorServiceTest {

    private val actors = mockk<ActorRepository>()
    private val actorVideos = mockk<ActorVideoRepository>()
    private val videos = mockk<VideoCatalog>()
    private val service = ActorService(
        actors = actors,
        actorVideos = actorVideos,
        videos = videos,
        actorValidator = ActorValidator(),
        uuidGenerator = UuidGenerator(),
    )

    @Test
    fun `create saves actor and synchronizes videos`() {
        val videoIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        val actor = actorEntity()
        every { actors.save(any()) } returns actor
        every { videos.findByIds(videoIds) } returns videoIds.map(::videoItem)
        every { actorVideos.findAllByIdActorId(actor.id) } returns emptyList()
        every { actorVideos.deleteAllByIdActorId(actor.id) } just runs
        every { actorVideos.saveAll(any<Iterable<ActorVideoEntity>>()) } returns emptyList()

        val result = service.create(actorInput(videoIds))

        assertEquals(actor.id, result.id)
        verify { actors.save(any()) }
        verify { actorVideos.deleteAllByIdActorId(actor.id) }
        verify { actorVideos.saveAll(any<Iterable<ActorVideoEntity>>()) }
    }

    @Test
    fun `create rejects more than thirty videos`() {
        every { actors.save(any()) } returns actorEntity()
        val input = actorInput((1..31).map { UUID.randomUUID() })

        val exception = assertFailsWith<IllegalArgumentException> {
            service.create(input)
        }

        assertEquals("An actor can have at most 30 videos", exception.message)
    }

    @Test
    fun `create accepts exactly thirty videos`() {
        val actor = actorEntity()
        val videoIds = (1..30).map { UUID.randomUUID() }
        every { actors.save(any()) } returns actor
        every { videos.findByIds(videoIds) } returns videoIds.map(::videoItem)
        every { actorVideos.findAllByIdActorId(actor.id) } returns emptyList()
        every { actorVideos.deleteAllByIdActorId(actor.id) } just runs
        every { actorVideos.saveAll(any<Iterable<ActorVideoEntity>>()) } returns emptyList()

        val result = service.create(actorInput(videoIds))

        assertEquals(actor.id, result.id)
        verify { videos.findByIds(videoIds) }
        verify { actorVideos.saveAll(any<Iterable<ActorVideoEntity>>()) }
    }

    @Test
    fun `create stores distinct video links`() {
        val actor = actorEntity()
        val videoId = UUID.randomUUID()
        val videoIds = listOf(videoId, videoId)
        every { actors.save(any()) } returns actor
        every { videos.findByIds(listOf(videoId)) } returns listOf(videoItem(videoId))
        every { actorVideos.findAllByIdActorId(actor.id) } returns emptyList()
        every { actorVideos.deleteAllByIdActorId(actor.id) } just runs
        every {
            actorVideos.saveAll(match<Iterable<ActorVideoEntity>> { entities -> entities.count() == 1 })
        } returns emptyList()

        service.create(actorInput(videoIds))

        verify {
            actorVideos.saveAll(match<Iterable<ActorVideoEntity>> { entities -> entities.count() == 1 })
        }
    }

    @Test
    fun `create rejects missing videos`() {
        val actor = actorEntity()
        val videoIds = listOf(UUID.randomUUID(), UUID.randomUUID())
        every { actors.save(any()) } returns actor
        every { videos.findByIds(videoIds) } returns listOf(videoItem(videoIds.first()))

        val exception = assertFailsWith<IllegalArgumentException> {
            service.create(actorInput(videoIds))
        }

        assertEquals("One or more videos were not found", exception.message)
        verify(exactly = 0) { actorVideos.deleteAllByIdActorId(any()) }
        verify(exactly = 0) { actorVideos.saveAll(any<Iterable<ActorVideoEntity>>()) }
    }

    @Test
    fun `get returns actor details with films sorted by release year and name`() {
        val firstVideoId = UUID.randomUUID()
        val secondVideoId = UUID.randomUUID()
        val actor = actorEntity()
        every { actors.findById(actor.id) } returns Optional.of(actor)
        every { actorVideos.findAllByIdActorId(actor.id) } returns listOf(
            ActorVideoEntity(id = ActorVideoId(actorId = actor.id, videoId = firstVideoId)),
            ActorVideoEntity(id = ActorVideoId(actorId = actor.id, videoId = secondVideoId)),
        )
        every { videos.findByIds(listOf(firstVideoId, secondVideoId)) } returns listOf(
            videoItem(id = firstVideoId, name = "Older film", releaseYear = 1999),
            videoItem(id = secondVideoId, name = "Newer film", releaseYear = 2020),
        )

        val result = service.get(actor.id)

        assertEquals(actor.id, result.id)
        assertEquals(2, result.filmography.filmsCount)
    }

    @Test
    fun `update changes actor and replaces video links`() {
        val actor = actorEntity()
        val videoId = UUID.randomUUID()
        every { actors.findById(actor.id) } returns Optional.of(actor)
        every { actors.save(actor) } returns actor
        every { videos.findByIds(listOf(videoId)) } returns listOf(videoItem(videoId))
        every { actorVideos.findAllByIdActorId(actor.id) } returns emptyList()
        every { actorVideos.deleteAllByIdActorId(actor.id) } just runs
        every { actorVideos.saveAll(any<Iterable<ActorVideoEntity>>()) } returns emptyList()

        val input = actorInput(listOf(videoId)).let { actorInput ->
            actorInput.copy(filmography = actorInput.filmography.copy(startedYear = 1980, endedYear = 2020))
        }
        val result = service.update(ActorUpdateInput(id = actor.id, actor = input))

        assertEquals(actorInput(listOf(videoId)).fullName, actor.fullName)
        assertEquals(actor.id, result.id)
        assertEquals(1980, result.filmography.startedYear)
        assertEquals(2020, result.filmography.endedYear)
        verify { actors.save(actor) }
        verify { actorVideos.deleteAllByIdActorId(actor.id) }
        verify { actorVideos.saveAll(any<Iterable<ActorVideoEntity>>()) }
    }

    @Test
    fun `delete removes existing actor`() {
        val actor = actorEntity()
        every { actors.findById(actor.id) } returns Optional.of(actor)
        every { actors.delete(actor) } just runs

        service.delete(actor.id)

        verify { actors.delete(actor) }
    }

    @Test
    fun `get fails when actor does not exist`() {
        every { actors.findById(actorId) } returns Optional.empty()

        val exception = assertFailsWith<NoSuchElementException> {
            service.get(actorId)
        }

        assertTrue(exception.message!!.contains("Entity with id=$actorId was not found"))
    }

    @Test
    fun `update fails when actor does not exist`() {
        every { actors.findById(actorId) } returns Optional.empty()

        val exception = assertFailsWith<NoSuchElementException> {
            service.update(ActorUpdateInput(id = actorId, actor = actorInput()))
        }

        assertTrue(exception.message!!.contains("Entity with id=$actorId was not found"))
    }

    @Test
    fun `list returns actors with aggregated filmography`() {
        val actor = actorEntity()
        val videoId = UUID.randomUUID()
        val link = ActorVideoEntity(id = ActorVideoId(actorId = actor.id, videoId = videoId))
        every { actors.findAllByOrderByFullNameAsc(any()) } returns SliceImpl(listOf(actor))
        every { actorVideos.findAllByIdActorIdIn(listOf(actor.id)) } returns listOf(link)
        every { videos.findByIds(listOf(videoId)) } returns listOf(videoItem(videoId))

        val result = service.list(ActorListInput(page = 0, size = 10, query = null))

        assertEquals(1, result.size)
        assertEquals(actor.id, result.single().id)
        assertEquals(1, result.single().filmography.filmsCount)
        assertEquals(1999, result.single().filmography.startedYear)
        assertEquals(1999, result.single().filmography.endedYear)
        verify { actorVideos.findAllByIdActorIdIn(listOf(actor.id)) }
    }

    @Test
    fun `list normalizes query and delegates typo tolerant lookup`() {
        val pageable = PageRequest.of(0, 12)
        every { actors.searchByFullName("кеяну", pageable) } returns SliceImpl(emptyList())

        val result = service.list(
            ActorListInput(page = 0, size = 12, query = "  Кеяну  ")
        )

        assertTrue(result.isEmpty())
        verify { actors.searchByFullName("кеяну", pageable) }
    }

    @Test
    fun `list combines name with birth date range`() {
        val pageable = PageRequest.of(0, 12)
        every {
            actors.filterByNameAndBirthDate(
                query = "кеяну",
                bornAfter = "1960-01-01",
                bornBefore = "1970-12-31",
                pageable = pageable,
            )
        } returns SliceImpl(emptyList())

        val result = service.list(
            ActorListInput(
                page = 0,
                size = 12,
                query = "Кеяну",
                bornAfter = LocalDate.parse("1960-01-01"),
                bornBefore = LocalDate.parse("1970-12-31"),
            )
        )

        assertTrue(result.isEmpty())
        verify {
            actors.filterByNameAndBirthDate(
                query = "кеяну",
                bornAfter = "1960-01-01",
                bornBefore = "1970-12-31",
                pageable = pageable,
            )
        }
    }

    @Test
    fun `list rejects invalid page`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            service.list(ActorListInput(page = -1, size = 10, query = null))
        }

        assertEquals("Page must be non-negative and size must be between 1 and 100", exception.message)
    }

    @Test
    fun `list rejects invalid size`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            service.list(ActorListInput(page = 0, size = 101, query = null))
        }

        assertEquals("Page must be non-negative and size must be between 1 and 100", exception.message)
    }

    @Test
    fun `list rejects too long query`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            service.list(ActorListInput(page = 0, size = 10, query = "a".repeat(256)))
        }

        assertEquals("Search query is too long", exception.message)
    }

    @Test
    fun `list rejects reversed birth date range`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            service.list(
                ActorListInput(
                    page = 0,
                    size = 10,
                    query = null,
                    bornAfter = LocalDate.of(2000, 1, 1),
                    bornBefore = LocalDate.of(1990, 1, 1),
                )
            )
        }

        assertEquals("Birth date range is invalid", exception.message)
    }

    @Test
    fun `find by video ids processes input in batches`() {
        val videoIds = (1..501).map { UUID.randomUUID() }
        every { actorVideos.findAllByIdVideoIdIn(any()) } answers {
            val batch = firstArg<Collection<UUID>>()
            listOf(
                ActorVideoEntity(
                    id = ActorVideoId(
                        actorId = actorId,
                        videoId = batch.first(),
                    )
                )
            )
        }
        every { actors.findAllById(any<Iterable<UUID>>()) } returns listOf(actorEntity())

        val result = service.findByVideoIds(videoIds)

        assertEquals(2, result.size)
        verify(exactly = 2) { actorVideos.findAllByIdVideoIdIn(any()) }
        verify(exactly = 2) { actors.findAllById(any<Iterable<UUID>>()) }
    }

    @Test
    fun `find by empty video ids does not query repositories`() {
        val result = service.findByVideoIds(emptyList())

        assertEquals(emptyMap(), result)
        verify(exactly = 0) { actors.findAllById(any<Iterable<UUID>>()) }
        verify(exactly = 0) { actorVideos.findAllByIdVideoIdIn(any()) }
    }
}
