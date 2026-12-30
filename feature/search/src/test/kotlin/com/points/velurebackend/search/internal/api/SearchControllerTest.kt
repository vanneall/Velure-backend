package com.points.velurebackend.search.internal.api

import com.points.velurebackend.core.api.actor.ActorRegistry
import com.points.velurebackend.core.api.actor.ActorSummary
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import com.points.velurebackend.search.internal.domain.services.SearchService
import com.points.velurebackend.video.FilmMatch
import com.points.velurebackend.video.VideoCatalog
import io.mockk.Called
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.net.URI
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit

class SearchControllerTest {
    private val registry = mockk<ActorRegistry>()
    private val previewUrl = URI.create("https://example.org/preview")
    private val catalog = mockk<VideoCatalog>()
    private val mvc = MockMvcBuilders
        .standaloneSetup(SearchController(SearchService(catalog, registry)))
        .setControllerAdvice(ApplicationControllerAdvice())
        .build()

    @Test
    fun `normalized query returns films before actors with original JSON fields`() {
        val filmId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        every { catalog.findFilms("мир", 6) } returns listOf(FilmMatch(filmId, "Мир", "cover", previewUrl))
        every { registry.findActors("мир", 6) } returns listOf(ActorSummary(actorId, "Миронов", "avatar"))

        mvc.perform(get("/api/v1/search").param("query", "  МиР "))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(filmId.toString()))
            .andExpect(jsonPath("$[0].type").value("film"))
            .andExpect(jsonPath("$[0].text").value("Мир"))
            .andExpect(jsonPath("$[0].film_cover_url").value("cover"))
            .andExpect(jsonPath("$[0].preview_url").value("https://example.org/preview"))
            .andExpect(jsonPath("$[1].id").value(actorId.toString()))
            .andExpect(jsonPath("$[1].type").value("actor"))
            .andExpect(jsonPath("$[1].text").value("Миронов"))
            .andExpect(jsonPath("$[1].avatar_url").value("avatar"))
    }

    @Test
    fun `film without preview has no preview URL`() {
        every { catalog.findFilms("мир", 6) } returns listOf(FilmMatch(UUID.randomUUID(), "Мир", null, null))
        every { registry.findActors("мир", 6) } returns emptyList()

        mvc.perform(get("/api/v1/search").param("query", "мир"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].text").value("Мир"))
            .andExpect(jsonPath("$[0].preview_url").doesNotExist())
    }

    @Test
    fun `blank query skips database access`() {
        mvc.perform(get("/api/v1/search").param("query", "   "))
            .andExpect(status().isOk)
            .andExpect(content().string("[]"))
        verify { listOf(catalog, registry) wasNot Called }
    }

    @Test
    fun `length limit applies after trimming`() {
        val query = "a".repeat(255)
        every { catalog.findFilms(query, 6) } returns emptyList()
        every { registry.findActors(query, 6) } returns emptyList()
        mvc.perform(get("/api/v1/search").param("query", " $query "))
            .andExpect(status().isOk)
    }

    @Test
    fun `missing and oversized queries fail before database access`() {
        mvc.perform(get("/api/v1/search")).andExpect(status().isBadRequest)
        mvc.perform(get("/api/v1/search").param("query", "a".repeat(256)))
            .andExpect(status().isBadRequest)
        verify { listOf(catalog, registry) wasNot Called }
    }

    @Test
    fun `film and actor queries run concurrently`() {
        val barrier = CyclicBarrier(2)
        every { catalog.findFilms("мир", 6) } answers {
            barrier.await(5, TimeUnit.SECONDS)
            listOf(FilmMatch(UUID.randomUUID(), "Мир", null, null))
        }
        every { registry.findActors("мир", 6) } answers {
            barrier.await(5, TimeUnit.SECONDS)
            listOf(ActorSummary(UUID.randomUUID(), "Миронов", null))
        }

        mvc.perform(get("/api/v1/search").param("query", "мир"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].type").value("film"))
            .andExpect(jsonPath("$[1].type").value("actor"))
    }

    @Test
    fun `failed actor query keeps films`() {
        every { catalog.findFilms("мир", 6) } returns listOf(FilmMatch(UUID.randomUUID(), "Мир", null, previewUrl))
        every { registry.findActors("мир", 6) } throws IllegalStateException("Actors unavailable")

        mvc.perform(get("/api/v1/search").param("query", "мир"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].type").value("film"))
            .andExpect(jsonPath("$[0].preview_url").value("https://example.org/preview"))
    }

    @Test
    fun `failed film query keeps actors`() {
        every { catalog.findFilms("мир", 6) } throws IllegalStateException("Films unavailable")
        every { registry.findActors("мир", 6) } returns listOf(ActorSummary(UUID.randomUUID(), "Миронов", null))

        mvc.perform(get("/api/v1/search").param("query", "мир"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].type").value("actor"))
            .andExpect(jsonPath("$[0].text").value("Миронов"))
    }

    @Test
    fun `both queries failing returns an empty list`() {
        every { catalog.findFilms("мир", 6) } throws IllegalStateException("Films unavailable")
        every { registry.findActors("мир", 6) } throws IllegalStateException("Actors unavailable")

        mvc.perform(get("/api/v1/search").param("query", "мир"))
            .andExpect(status().isOk)
            .andExpect(content().string("[]"))
    }

    @Test
    fun `cancellation propagates to caller`() {
        every { catalog.findFilms("мир", 6) } throws CancellationException()
        every { registry.findActors("мир", 6) } returns emptyList()

        assertThrows(CancellationException::class.java) {
            runBlocking { SearchService(catalog, registry).search("мир") }
        }
    }
}
