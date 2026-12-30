package com.points.velurebackend.review.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import com.points.velurebackend.review.internal.ReviewTestHelper.review
import com.points.velurebackend.review.internal.ReviewTestHelper.userId
import com.points.velurebackend.review.internal.ReviewTestHelper.videoId
import com.points.velurebackend.review.internal.api.extensions.toResponse
import com.points.velurebackend.review.internal.api.generated.model.ReviewListResponse
import com.points.velurebackend.review.internal.errors.ReviewAlreadyExistsException
import com.points.velurebackend.review.internal.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.errors.ReviewFieldError
import com.points.velurebackend.review.internal.errors.ReviewValidationException
import com.points.velurebackend.review.internal.errors.ReviewVideoNotFoundException
import com.points.velurebackend.review.internal.domain.services.ReviewService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.http.MediaType
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule

class ReviewControllerTest {

    private val service = mockk<ReviewService>()
    private val currentUser = mockk<CurrentUserProvider>()
    private val controller = ReviewController(service, currentUser)
    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUp() {
        mockMvc = MockMvcBuilders
            .standaloneSetup(controller)
            .setControllerAdvice(ReviewControllerAdvice(), ApplicationControllerAdvice())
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
        every { service.getReviews(any()) } returns ReviewListResponse(
            items = listOf(review().toResponse("Иван Петров")),
        )

        val result = mockMvc.perform(
            get("/api/v1/videos/{videoId}/reviews", videoId)
                .param("page", "0")
                .param("size", "7")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponse(result, "controller/review-list-response.json")
        verify { service.getReviews(match { it.size == 7 }) }
    }

    @Test
    fun `put review returns contract response`() {
        every { currentUser.requireId() } returns userId
        every { service.upsertWithAuthor(any()) } returns review().toResponse("Иван Петров")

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
        verify { service.upsertWithAuthor(any()) }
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
        every { service.getReviews(any()) } throws ReviewVideoNotFoundException()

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
        verify(exactly = 0) { service.getReviews(any()) }
    }

    @Test
    fun `negative pagination and zero size reach the service`() {
        every { service.getReviews(any()) } returns ReviewListResponse(items = emptyList())
        for ((page, size) in listOf(-1 to 20, 2 to -1, -1 to -1, 2 to 0)) {
            mockMvc.perform(
                get("/api/v1/videos/{videoId}/reviews", videoId)
                    .param("page", page.toString())
                    .param("size", size.toString())
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.items").isEmpty)
        }
    }

    @Test
    fun `invalid model attribute returns typed validation response`() {
        val result = mockMvc.perform(
            get("/api/v1/videos/{videoId}/reviews", videoId)
                .param("page", "wrong")
                .param("size", "20")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(result, "controller/review-query-validation-error-response.json")
        verify(exactly = 0) { service.getReviews(any()) }
    }

    @Test
    fun `invalid request body returns typed validation response`() {
        val result = mockMvc.perform(
            put("/api/v1/videos/{videoId}/reviews", videoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":11}")
                .accept(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andReturn()

        assertJsonResponseIgnoringTimestamp(result, "controller/review-validation-error-response.json")
        verify(exactly = 0) { service.upsertWithAuthor(any()) }
    }

    @Test
    fun `invalid size is rejected using the public query parameter name`() {
        for (size in listOf("101", "wrong")) {
            mockMvc.perform(get("/api/v1/videos/{videoId}/reviews", videoId).param("size", size))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field_name").value("size"))
        }
        verify(exactly = 0) { service.getReviews(any()) }
    }

    @Test
    fun `unsupported sort is rejected before the service`() {
        mockMvc.perform(get("/api/v1/videos/{videoId}/reviews", videoId).param("sort", "UNKNOWN"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details[0].field_name").value("sort"))
        verify(exactly = 0) { service.getReviews(any()) }
    }

    @Test
    fun `Spring reports both invalid review fields before calling the service`() {
        val body = """{"rating":0,"comment":"${"x".repeat(256)}"}"""
        putReview(body)
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details.length()").value(2))
            .andExpect(jsonPath("$.details[?(@.field_name == 'rating')]").isNotEmpty)
            .andExpect(jsonPath("$.details[?(@.field_name == 'comment')]").isNotEmpty)
        verify(exactly = 0) { service.upsertWithAuthor(any()) }
    }

    @Test
    fun `domain validation maps each failed rule to its public field`() {
        every { currentUser.requireId() } returns userId
        every { service.upsertWithAuthor(any()) } throws ReviewValidationException(
            listOf(
                ReviewFieldError("rating", ReviewErrorCode.INVALID_RATING),
                ReviewFieldError("comment", ReviewErrorCode.COMMENT_TOO_LONG),
            )
        )
        putReview()
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("REVIEW.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.description").value("Review validation failed"))
            .andExpect(jsonPath("$.details.length()").value(2))
            .andExpect(jsonPath("$.details[0].code").value("REVIEW.INVALID_RATING"))
            .andExpect(jsonPath("$.details[0].field_name").value("rating"))
            .andExpect(jsonPath("$.details[0].description").value("Rating must be between 1 and 10"))
            .andExpect(jsonPath("$.details[1].code").value("REVIEW.COMMENT_TOO_LONG"))
            .andExpect(jsonPath("$.details[1].field_name").value("comment"))
            .andExpect(jsonPath("$.details[1].description").value("Comment must not exceed 255 characters"))
    }

    @Test
    fun `single domain pagination error keeps its specific code`() {
        every { service.getReviews(any()) } throws ReviewValidationException(
            listOf(ReviewFieldError("size", ReviewErrorCode.INVALID_PAGE_SIZE))
        )
        mockMvc.perform(get("/api/v1/videos/{videoId}/reviews", videoId))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("REVIEW.INVALID_PAGE_SIZE"))
            .andExpect(jsonPath("$.details[0].code").value("REVIEW.INVALID_PAGE_SIZE"))
            .andExpect(jsonPath("$.details[0].field_name").value("size"))
    }

    @Test
    fun `write failure returns a generic error without database details`() {
        every { currentUser.requireId() } returns userId
        every { service.upsertWithAuthor(any()) } throws DataAccessResourceFailureException("database details")

        val result = putReview()
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.code").value("APPLICATION.INTERNAL_ERROR"))
            .andExpect(jsonPath("$.description").value("Unexpected internal error"))
            .andExpect(jsonPath("$.details").isEmpty)
            .andExpect(jsonPath("$.timestamp").exists())
            .andReturn()
        assertTrue("database details" !in result.response.contentAsString)
    }

    @Test
    fun `concurrent insert returns conflict without database details`() {
        every { currentUser.requireId() } returns userId
        every { service.upsertWithAuthor(any()) } throws ReviewAlreadyExistsException(IllegalStateException("private"))
        val result = putReview()
            .andExpect(status().isConflict)
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.code").value("REVIEW.ALREADY_EXISTS"))
            .andExpect(jsonPath("$.description").value("Review already exists"))
            .andExpect(jsonPath("$.details").isEmpty)
            .andExpect(jsonPath("$.timestamp").exists())
            .andReturn()
        assertTrue("private" !in result.response.contentAsString)
    }

    @Test
    fun `missing video returns the same error on distribution and write`() {
        every { currentUser.requireId() } returns userId
        every { service.upsertWithAuthor(any()) } throws ReviewVideoNotFoundException()
        every { service.getRatingDistribution(videoId) } throws ReviewVideoNotFoundException()
        val distribution = mockMvc.perform(get("/api/v1/videos/{videoId}/reviews/distribution", videoId))
        for (result in listOf(distribution, putReview())) {
            result.andExpect(status().isNotFound)
            assertJsonResponseIgnoringTimestamp(result.andReturn(), "controller/review-not-found-response.json")
        }
    }

    private fun putReview(body: String = """{"rating":5}""") = mockMvc.perform(
        put("/api/v1/videos/{videoId}/reviews", videoId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
    )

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
