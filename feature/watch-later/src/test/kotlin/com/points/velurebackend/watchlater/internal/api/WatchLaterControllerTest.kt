package com.points.velurebackend.watchlater.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.watchhistory.WatchHistoryRegistry
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.watchlater.internal.data.WatchLaterRepository
import com.points.velurebackend.watchlater.internal.domain.WatchLaterService
import com.points.velurebackend.watchlater.internal.domain.WatchLaterValidator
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

class WatchLaterControllerTest {
    private val userId = UUID.randomUUID()
    private val videoId = UUID.randomUUID()
    private val path = "/api/v1/watch-later"
    private val currentUser = mock<CurrentUserProvider>()
    private val repository = mock<WatchLaterRepository>()
    private val videos = mock<VideoCatalog>()
    private val history = mock<WatchHistoryRegistry>()
    private val reviews = mock<ReviewRegistry>()
    private val service = WatchLaterService(repository, videos, WatchLaterValidator())
    private val controller = WatchLaterController(service, currentUser, history, reviews)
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
            .setControllerAdvice(WatchLaterControllerAdvice(), ApplicationControllerAdvice())
            .setMessageConverters(JacksonJsonHttpMessageConverter(mapper))
            .build()
    }

    private fun invalidFilters() = get(path)
        .param("size", "101")
        .param("query", "q".repeat(256))
        .param("genre", "g".repeat(101))

    @Test
    fun `Spring rejects invalid filters with public field names`() {
        mvc.perform(invalidFilters())
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details.length()").value(3))
            .andExpect(jsonPath("$.details[*].field_name").value(containsInAnyOrder("size", "query", "genre")))
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `domain validation without method interception returns all field codes`() {
        setupMvc(controller).perform(invalidFilters())
            .andExpect(status().isBadRequest)
            .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
            .andExpect(jsonPath("$.code").value("WATCH_LATER.INVALID_REQUEST"))
            .andExpect(jsonPath("$.description").value("Watch later request validation failed"))
            .andExpect(jsonPath("$.details.length()").value(3))
            .andExpect(jsonPath("$.details[0].field_name").value("size"))
            .andExpect(jsonPath("$.details[0].code").value("WATCH_LATER.INVALID_SIZE"))
            .andExpect(jsonPath("$.details[0].description").value("Size must not exceed 100"))
            .andExpect(jsonPath("$.details[1].field_name").value("query"))
            .andExpect(jsonPath("$.details[1].code").value("WATCH_LATER.QUERY_TOO_LONG"))
            .andExpect(jsonPath("$.details[2].field_name").value("genre"))
            .andExpect(jsonPath("$.details[2].code").value("WATCH_LATER.GENRE_TOO_LONG"))
            .andExpect(jsonPath("$.timestamp").value(endsWith("Z")))
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `empty pagination skips downstream lookups`() {
        for ((page, size) in listOf(-1 to 20, 1 to 0, 1 to -1, -1 to -1)) {
            mvc.perform(get(path).param("page", page.toString()).param("size", size.toString()))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.items").isEmpty)
        }
        verifyNoInteractions(repository, videos, history, reviews)
    }

    @Test
    fun `invalid pagination type and oversized page are rejected`() {
        for ((field, value) in listOf("size" to "101", "size" to "abc", "page" to "abc")) {
            mvc.perform(get(path).param(field, value))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field_name").value(field))
        }
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `invalid video ID is rejected on addition and deletion`() {
        for (request in listOf(put("$path/invalid"), delete("$path/invalid"))) {
            mvc.perform(request)
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field_name").value("video_id"))
        }
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `absent video returns public 404 without a write`() {
        mvc.perform(put("$path/$videoId"))
            .andExpect(status().isNotFound)
            .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
            .andExpect(jsonPath("$.code").value("WATCH_LATER.VIDEO_NOT_FOUND"))
            .andExpect(jsonPath("$.description").value("Video was not found"))
            .andExpect(jsonPath("$.details").isEmpty)
            .andExpect(jsonPath("$.timestamp").value(endsWith("Z")))
        verifyNoInteractions(repository)
    }

    @Test
    fun `adding removing and clearing remain idempotent`() {
        whenever(videos.exists(videoId)).thenReturn(true)
        whenever(repository.add(userId, videoId)).thenReturn(1, 0)
        whenever(repository.remove(userId, videoId)).thenReturn(1, 0)
        repeat(2) { mvc.perform(put("$path/$videoId")).andExpect(status().isNoContent) }
        repeat(2) { mvc.perform(delete("$path/$videoId")).andExpect(status().isNoContent) }
        repeat(2) { mvc.perform(delete(path)).andExpect(status().isNoContent) }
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
