package com.points.velurebackend.watchhistory.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.watchlater.WatchLaterRegistry
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.watchhistory.internal.data.WatchHistoryRepository
import com.points.velurebackend.watchhistory.internal.domain.WatchHistoryService
import com.points.velurebackend.watchhistory.internal.domain.WatchHistoryValidator
import org.hamcrest.Matchers.containsInAnyOrder
import org.hamcrest.Matchers.endsWith
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.aop.framework.ProxyFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.validation.beanvalidation.MethodValidationInterceptor
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.util.UUID
import kotlin.test.assertFalse

class WatchHistoryControllerTest {
    private val userId = UUID.randomUUID()
    private val videoId = UUID.randomUUID()
    private val path = "/api/v1/watch-history"
    private val currentUser = mock<CurrentUserProvider>()
    private val repository = mock<WatchHistoryRepository>()
    private val videos = mock<VideoCatalog>()
    private val watchLater = mock<WatchLaterRegistry>()
    private val reviews = mock<ReviewRegistry>()
    private val service = WatchHistoryService(repository, videos, WatchHistoryValidator())
    private val controller = WatchHistoryController(service, watchLater, currentUser, reviews)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        whenever(currentUser.requireId()).thenReturn(userId)
        val proxy = ProxyFactory(controller).apply {
            isProxyTargetClass = true
            addAdvice(MethodValidationInterceptor())
        }
        mvc = setupMvc(proxy.proxy)
    }

    private fun setupMvc(target: Any): MockMvc {
        val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
        return MockMvcBuilders.standaloneSetup(target)
            .setControllerAdvice(WatchHistoryControllerAdvice(), ApplicationControllerAdvice())
            .setMessageConverters(JacksonJsonHttpMessageConverter(mapper))
            .build()
    }

    private fun invalidFilters() = get(path)
        .param("limit", "101")
        .param("query", "q".repeat(256))
        .param("genre", "g".repeat(101))

    @Test
    fun `Spring rejects invalid filters with public field names`() {
        mvc.perform(invalidFilters())
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details.length()").value(3))
            .andExpect(jsonPath("$.details[*].field_name").value(containsInAnyOrder("limit", "query", "genre")))
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `domain validation without method interception returns all field codes`() {
        setupMvc(controller).perform(invalidFilters())
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
            .andExpect(jsonPath("$.code").value("WATCH_HISTORY.INVALID_REQUEST"))
            .andExpect(jsonPath("$.description").value("Watch history request validation failed"))
            .andExpect(jsonPath("$.details.length()").value(3))
            .andExpect(jsonPath("$.details[0].field_name").value("limit"))
            .andExpect(jsonPath("$.details[0].code").value("WATCH_HISTORY.INVALID_LIMIT"))
            .andExpect(jsonPath("$.details[0].description").value("Limit must not exceed 100"))
            .andExpect(jsonPath("$.details[1].field_name").value("query"))
            .andExpect(jsonPath("$.details[1].code").value("WATCH_HISTORY.QUERY_TOO_LONG"))
            .andExpect(jsonPath("$.details[2].field_name").value("genre"))
            .andExpect(jsonPath("$.details[2].code").value("WATCH_HISTORY.GENRE_TOO_LONG"))
            .andExpect(jsonPath("$.timestamp").value(endsWith("Z")))
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `empty pagination skips downstream lookups`() {
        for (route in listOf(path, "$path/continue")) {
            for ((limit, offset) in listOf(20 to -1, -1 to 5, -1 to -1, 0 to 1)) {
                mvc.perform(get(route).param("limit", limit.toString()).param("offset", offset.toString()))
                    .andExpect(status().isOk)
                    .andExpect(jsonPath("$.items").isEmpty)
            }
        }
        verifyNoInteractions(repository, videos, watchLater, reviews)
    }

    @Test
    fun `invalid pagination type and oversized limit are rejected`() {
        for (route in listOf(path, "$path/continue")) {
            for ((field, value) in listOf("limit" to "101", "limit" to "abc", "offset" to "abc")) {
                mvc.perform(get(route).param(field, value))
                    .andExpect(status().isBadRequest)
                    .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.details[0].field_name").value(field))
            }
        }
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `invalid video ID is rejected on update and deletion`() {
        for (request in listOf(delete("$path/invalid"), put("$path/invalid").contentType(APPLICATION_JSON).content("{}"))) {
            mvc.perform(request)
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field_name").value("video_id"))
        }
        verifyNoInteractions(repository, videos)
    }

    private fun update(body: String) = mvc.perform(put("$path/$videoId").contentType(APPLICATION_JSON).content(body))

    @Test
    fun `negative position is rejected before recording progress`() {
        update("""{"position_seconds":-1}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details[0].code").value("VALIDATION.FAILED"))
            .andExpect(jsonPath("$.details[0].field_name").value("position_seconds"))
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `malformed and incomplete request bodies return 400`() {
        for (body in listOf("{", "{}", """{"position_seconds":"wrong"}""")) {
            update(body).andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
                .andExpect(jsonPath("$.description").value("Request body is invalid"))
        }
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `absent video returns public 404 without a write`() {
        update("""{"position_seconds":1}""")
            .andExpect(status().isNotFound)
            .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
            .andExpect(jsonPath("$.code").value("WATCH_HISTORY.VIDEO_NOT_FOUND"))
            .andExpect(jsonPath("$.description").value("Video was not found"))
            .andExpect(jsonPath("$.details").isEmpty)
            .andExpect(jsonPath("$.timestamp").value(endsWith("Z")))
        verifyNoInteractions(repository)
    }

    @Test
    fun `deleting absent entries and empty history remains idempotent`() {
        repeat(2) {
            mvc.perform(delete("$path/$videoId")).andExpect(status().isNoContent)
            mvc.perform(delete(path)).andExpect(status().isNoContent)
        }
    }

    @Test
    fun `unexpected database failure does not expose internal details`() {
        whenever(repository.remove(userId, videoId)).thenThrow(DataIntegrityViolationException("database details"))
        val result = mvc.perform(delete("$path/$videoId"))
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.code").value("APPLICATION.INTERNAL_ERROR"))
            .andExpect(jsonPath("$.description").value("Unexpected internal error"))
            .andExpect(jsonPath("$.details").isEmpty)
            .andReturn()
        assertFalse("database details" in result.response.contentAsString)
    }
}
