package com.points.velurebackend.review.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.review.internal.ReviewTestHelper.review
import com.points.velurebackend.review.internal.ReviewTestHelper.userId
import com.points.velurebackend.review.internal.ReviewTestHelper.videoId
import com.points.velurebackend.review.internal.domain.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.domain.errors.ReviewException
import com.points.velurebackend.review.internal.domain.services.ReviewService
import com.points.velurebackend.review.internal.domain.models.ReviewListResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

class ReviewControllerTest {

    private val service = mockk<ReviewService>()
    private val currentUser = mockk<CurrentUserProvider>()
    private val controller = ReviewController(service, currentUser)
    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUp() {
        val authExceptionHandler = Class.forName(
            "com.points.velurebackend.auth.internal.api.handlers.ApiExceptionHandler"
        ).getDeclaredConstructor().apply {
            isAccessible = true
        }.newInstance()
        mockMvc = MockMvcBuilders
            .standaloneSetup(controller)
            .setControllerAdvice(authExceptionHandler, ReviewExceptionHandler())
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
    fun `get reviews returns contract response`() {
        coEvery { service.getByVideoWithAuthors(any()) } returns ReviewListResult(
            reviews = listOf(review()),
            authorNames = mapOf(userId to "Иван Петров"),
        )

        val result = mockMvc.perform(
            get("/api/v1/videos/{videoId}/reviews", videoId)
                .param("page", "0")
                .param("size", "20")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponse(result, "controller/review-list-response.json")
        coVerify { service.getByVideoWithAuthors(any()) }
    }

    @Test
    fun `put review returns contract response`() {
        every { currentUser.requireId() } returns userId
        every { service.upsert(any()) } returns review()
        every { service.findAuthorNames(listOf(userId)) } returns mapOf(userId to "Иван Петров")

        val result = mockMvc.perform(
            put("/api/v1/videos/{videoId}/reviews", videoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5,\"comment\":\"Отличный фильм\"}")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponse(result, "controller/review-response.json")
        verify { service.upsert(any()) }
    }

    @Test
    fun `delete review returns no content`() {
        every { currentUser.requireId() } returns userId
        every { service.remove(userId, videoId) } just runs

        mockMvc.perform(delete("/api/v1/videos/{videoId}/reviews", videoId))
            .andExpect(status().isNoContent)
            .andExpect(content().string(""))

        verify { service.remove(userId, videoId) }
    }

    @Test
    fun `missing video returns typed not found response`() {
        coEvery { service.getByVideoWithAuthors(any()) } throws ReviewException(
            ReviewErrorCode.VIDEO_NOT_FOUND,
            "Video was not found",
        )

        val result = mockMvc.perform(
            get("/api/v1/videos/{videoId}/reviews", videoId)
                .param("page", "0")
                .param("size", "20")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isNotFound)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(result, "controller/review-not-found-response.json")
    }

    @Test
    fun `invalid video id returns typed type mismatch response`() {
        val result = mockMvc.perform(
            get("/api/v1/videos/{videoId}/reviews", "not-a-uuid")
                .param("page", "0")
                .param("size", "20")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(result, "controller/review-type-mismatch-response.json")
        coVerify(exactly = 0) { service.getByVideoWithAuthors(any()) }
    }

    @Test
    fun `invalid model attribute returns typed validation response`() {
        val result = mockMvc.perform(
            get("/api/v1/videos/{videoId}/reviews", videoId)
                .param("page", "-1")
                .param("size", "20")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(result, "controller/review-query-validation-error-response.json")
        coVerify(exactly = 0) { service.getByVideoWithAuthors(any()) }
    }

    @Test
    fun `invalid request body returns typed validation response`() {
        val result = mockMvc.perform(
            put("/api/v1/videos/{videoId}/reviews", videoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":6}")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(result, "controller/review-validation-error-response.json")
        verify(exactly = 0) { service.upsert(any()) }
    }

    private fun assertJsonResponse(result: MvcResult, resource: String) {
        assertEquals(
            serializeJson(readResource(resource)),
            serializeJson(result.response.contentAsString),
        )
    }

    private fun assertJsonResponseIgnoringTimestamp(result: MvcResult, resource: String) {
        val actualJson = result.response.contentAsString
        val actualTimestamp = objectMapper.readTree(actualJson)["timestamp"]?.toString()?.trim('"')
        assertTrue(!actualTimestamp.isNullOrBlank())
        assertEquals(
            serializeJson(readResource(resource)),
            serializeJson(actualJson.replace(TIMESTAMP_PATTERN, "\"timestamp\":\"{{timestamp}}\"")),
        )
    }

    private fun readResource(resource: String): String =
        checkNotNull(javaClass.classLoader.getResource(resource)).readText()

    private fun serializeJson(json: String): String =
        objectMapper.writeValueAsString(objectMapper.readTree(json))

    private companion object {
        val TIMESTAMP_PATTERN = Regex("\"timestamp\"\\s*:\\s*\"[^\"]+\"")
        val objectMapper = JsonMapper.builder()
            .addModule(KotlinModule.Builder().build())
            .build()
    }
}
