package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.ActorTestHelper.actorDetails
import com.points.velurebackend.actor.internal.ActorTestHelper.actorId
import com.points.velurebackend.actor.internal.ActorTestHelper.actorListItem
import com.points.velurebackend.actor.internal.ActorTestHelper.videoItem
import com.points.velurebackend.actor.internal.domain.models.ActorListInput
import com.points.velurebackend.actor.internal.domain.models.ActorVideoDetails
import com.points.velurebackend.actor.internal.domain.models.ActorVideoListInput
import com.points.velurebackend.actor.internal.domain.services.ActorService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule

class ActorControllerTest {

    private val service = mockk<ActorService>()
    private val controller = ActorController(service)
    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUp() {
        val exceptionHandler = Class.forName(
            "com.points.velurebackend.auth.internal.api.handlers.ApiExceptionHandler"
        ).getDeclaredConstructor().apply {
            isAccessible = true
        }.newInstance()
        mockMvc = MockMvcBuilders
            .standaloneSetup(controller)
            .setControllerAdvice(exceptionHandler)
            .setMessageConverters(
                JacksonJsonHttpMessageConverter(
                    JsonMapper.builder()
                        .addModule(KotlinModule.Builder().build())
                        .build()
                )
            )
            .build()
    }

    @Test
    fun `get actors returns contract response`() {
        every { service.getActorDetails(any<ActorListInput>()) } returns listOf(actorListItem())

        val result = mockMvc.perform(
            get("/api/v1/actors")
                .param("page", "0")
                .param("size", "20")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponse(
            result = result,
            resource = "controller/actor-list-response.json",
            replacements = mapOf("{{actorId}}" to actorId.toString()),
        )

        verify { service.getActorDetails(any<ActorListInput>()) }
    }

    @Test
    fun `get actor returns contract response`() {
        val filmId = java.util.UUID.randomUUID()
        every { service.getActorDetailsById(actorId) } returns actorDetails(films = listOf(videoItem(filmId)))

        val result = mockMvc.perform(
            get("/api/v1/actors/{actorId}", actorId)
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponse(
            result = result,
            resource = "controller/actor-details-response.json",
            replacements = mapOf(
                "{{actorId}}" to actorId.toString(),
                "{{filmId}}" to filmId.toString(),
            ),
        )

        verify { service.getActorDetailsById(actorId) }
    }

    @Test
    fun `get actor videos includes video metadata and rating summary`() {
        val filmId = java.util.UUID.randomUUID()
        coEvery {
            service.getActorVideos(ActorVideoListInput(actorId = actorId, limit = 10, offset = 0, query = "matrix"))
        } returns listOf(
            ActorVideoDetails(
                id = filmId,
                title = "The Matrix",
                rating = 4.5,
                releaseYear = 1999,
                previewUrl = java.net.URI.create("https://example.com/preview.mp4"),
            )
        )

        val result = mockMvc.perform(
            get("/api/v1/actors/{actorId}/videos", actorId)
                .param("limit", "10")
                .param("offset", "0")
                .param("query", "matrix")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        val responseJson = result.response.contentAsString
        assertTrue(responseJson.contains("\"preview_url\":\"https://example.com/preview.mp4\""))
        assertTrue(responseJson.contains("\"rating\":4.5"))
        assertTrue(responseJson.contains("\"release_year\":1999"))
        assertTrue(!responseJson.contains("description"))
        assertTrue(!responseJson.contains("genres"))
        coVerify {
            service.getActorVideos(ActorVideoListInput(actorId = actorId, limit = 10, offset = 0, query = "matrix"))
        }
    }

    @Test
    fun `get actors by ids returns actors in requested order`() {
        val secondActorId = java.util.UUID.randomUUID()
        val ids = listOf(actorId, secondActorId)
        every { service.getActorDetailsByIds(ids) } returns listOf(
            actorDetails(actorId),
            actorDetails(secondActorId),
        )

        mockMvc.perform(
            get("/api/v1/actors/by-ids")
                .param("ids", actorId.toString(), secondActorId.toString())
                .accept(MediaType.APPLICATION_JSON)
        ).andExpect(status().isOk)

        verify { service.getActorDetailsByIds(ids) }
    }

    @Test
    fun `post actor returns created contract response`() {
        every { service.createActor(any()) } returns actorDetails()

        val result = mockMvc.perform(
            post("/api/v1/actors")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validActorRequest())
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isCreated)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponse(
            result = result,
            resource = "controller/actor-create-response.json",
            replacements = mapOf("{{actorId}}" to actorId.toString()),
        )

        verify { service.createActor(any()) }
    }

    @Test
    fun `put actor returns updated contract response`() {
        every { service.updateActor(any()) } returns actorDetails()

        val result = mockMvc.perform(
            put("/api/v1/actors/{actorId}", actorId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(validActorRequest())
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponse(
            result = result,
            resource = "controller/actor-update-response.json",
            replacements = mapOf("{{actorId}}" to actorId.toString()),
        )

        verify { service.updateActor(match { updateInput -> updateInput.id == actorId }) }
    }

    @Test
    fun `delete actor returns no content`() {
        every { service.deleteActorById(actorId) } returns Unit

        mockMvc.perform(delete("/api/v1/actors/{actorId}", actorId))
            .andExpect(status().isNoContent)
            .andExpect(content().string(""))

        verify { service.deleteActorById(actorId) }
    }

    @Test
    fun `delete actors by ids returns no content`() {
        val ids = listOf(actorId, java.util.UUID.randomUUID())
        every { service.deleteActorsByIds(ids) } returns Unit

        mockMvc.perform(
            delete("/api/v1/actors")
                .param("ids", *ids.map { actorId -> actorId.toString() }.toTypedArray())
        )
            .andExpect(status().isNoContent)
            .andExpect(content().string(""))

        verify { service.deleteActorsByIds(ids) }
    }

    @Test
    fun `invalid service argument returns typed error response`() {
        every { service.createActor(any()) } throws IllegalArgumentException("Full name is invalid")

        val result = mockMvc.perform(
            post("/api/v1/actors")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validActorRequest())
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(
            result = result,
            resource = "controller/actor-error-response.json",
        )
    }

    @Test
    fun `missing actor returns typed not found response`() {
        every { service.getActorDetailsById(actorId) } throws NoSuchElementException(
            "Entity with id=$actorId was not found"
        )

        val result = mockMvc.perform(
            get("/api/v1/actors/{actorId}", actorId)
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isNotFound)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(
            result = result,
            resource = "controller/actor-not-found-response.json",
            replacements = mapOf("{{actorId}}" to actorId.toString()),
        )
    }

    @Test
    fun `invalid body returns typed validation response`() {
        every { service.createActor(any()) } returns actorDetails()

        val result = mockMvc.perform(
            post("/api/v1/actors")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validActorRequest().replace("Keanu Reeves", ""))
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(
            result = result,
            resource = "controller/actor-validation-error-response.json",
        )
        verify(exactly = 0) { service.createActor(any()) }
    }

    @Test
    fun `invalid actor id returns typed type mismatch response`() {
        val result = mockMvc.perform(
            get("/api/v1/actors/{actorId}", "not-a-uuid")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(
            result = result,
            resource = "controller/actor-type-mismatch-response.json",
        )
        verify(exactly = 0) { service.getActorDetailsById(any()) }
    }

    @Test
    fun `invalid model attribute returns typed validation response`() {
        val result = mockMvc.perform(
            get("/api/v1/actors")
                .param("page", "-1")
                .param("size", "20")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(
            result = result,
            resource = "controller/actor-query-validation-error-response.json",
        )
        verify(exactly = 0) { service.getActorDetails(any<ActorListInput>()) }
    }

    private fun validActorRequest() = """
        {
          "full_name": "Keanu Reeves",
          "birth_info": {"date": "1964-09-02", "country": "Canada"},
          "biography": "Actor",
          "avatar_url": "https://example.com/avatar.jpg",
          "filmography": {"video_ids": []}
        }
    """.trimIndent()

    private fun assertJsonResponse(
        result: MvcResult,
        resource: String,
        replacements: Map<String, String> = emptyMap(),
    ) {
        val expectedJson = readResource(resource, replacements + ("{{actorAge}}" to java.time.Period.between(java.time.LocalDate.of(1964, 9, 2), java.time.LocalDate.now(java.time.ZoneOffset.UTC)).years.toString()))
        assertEquals(
            serializeJson(expectedJson),
            serializeJson(result.response.contentAsString),
        )
    }

    private fun assertJsonResponseIgnoringTimestamp(
        result: MvcResult,
        resource: String,
        replacements: Map<String, String> = emptyMap(),
    ) {
        val expectedJson = readResource(resource, replacements)
        val actualJson = result.response.contentAsString
        val actualNode = objectMapper.readTree(actualJson)
        val actualTimestamp = actualNode["timestamp"]?.toString()?.trim('"')

        assertTrue(!actualTimestamp.isNullOrBlank())
        assertEquals(
            serializeJson(expectedJson),
            serializeJson(actualJson.replace(TIMESTAMP_PATTERN, "\"timestamp\":\"{{timestamp}}\"")),
        )
    }

    private fun readResource(
        resource: String,
        replacements: Map<String, String> = emptyMap(),
    ): String = replacements.entries.fold(
        initial = checkNotNull(javaClass.classLoader.getResource(resource)).readText(),
    ) { json, (placeholder, value) ->
        json.replace(placeholder, value)
    }

    private fun serializeJson(json: String): String =
        objectMapper.writeValueAsString(objectMapper.readTree(json))

    private companion object {
        val TIMESTAMP_PATTERN = Regex("\"timestamp\"\\s*:\\s*\"[^\"]+\"")
        val objectMapper = JsonMapper.builder()
            .addModule(KotlinModule.Builder().build())
            .build()
    }
}
