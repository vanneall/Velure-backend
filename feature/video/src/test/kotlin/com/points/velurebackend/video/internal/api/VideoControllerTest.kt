package com.points.velurebackend.video.internal.api

import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import com.points.velurebackend.video.internal.api.controllers.GenreController
import com.points.velurebackend.video.internal.api.controllers.VideoController
import com.points.velurebackend.video.internal.api.handlers.VideoControllerAdvice
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.repositories.GenreRepository
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.domain.services.GenreService
import com.points.velurebackend.video.internal.domain.services.VideoService
import com.points.velurebackend.video.internal.domain.services.VideoValidator
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import com.points.velurebackend.video.internal.errors.VideoStorageUnavailableException
import com.points.velurebackend.video.internal.uploadingVideo
import org.hamcrest.Matchers.endsWith
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.util.UUID
import kotlin.test.assertFalse

class VideoControllerTest {
    private val id = UUID.randomUUID()
    private val path = "/api/v1/videos"
    private val repository = mock<VideoRepository>()
    private val genres = mock<GenreRepository>()
    private val storage = mock<VideoStorage>()
    private val validator = VideoValidator()
    private val genreService = GenreService(genres, validator)
    private val service = VideoService(repository, storage, mock(), genreService, mock(), validator)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
        mvc = MockMvcBuilders.standaloneSetup(
            VideoController(service, mock(), mock(), mock(), mock(), mock()),
            GenreController(genreService),
        ).setControllerAdvice(VideoControllerAdvice(), ApplicationControllerAdvice())
            .setMessageConverters(JacksonJsonHttpMessageConverter(mapper))
            .build()
    }

    private fun ResultActions.error(http: Int, code: String, description: String) =
        andExpect(status().`is`(http))
            .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
            .andExpect(jsonPath("$.code").value(code))
            .andExpect(jsonPath("$.description").value(description))
            .andExpect(jsonPath("$.timestamp").value(endsWith("Z")))

    @Test
    fun `upload aggregates metadata violations before storage`() {
        val body = """{
            "original_name":"a.mp4","content_type":"video/mp4","size_bytes":1,
            "title":" ","film_cover_url":"http://example.org"
        }"""
        mvc.perform(post("$path/uploads").contentType(APPLICATION_JSON).content(body))
            .error(400, "VIDEO.INVALID_REQUEST", "Video request validation failed")
            .andExpect(jsonPath("$.details.length()").value(2))
            .andExpect(jsonPath("$.details[0].code").value("VIDEO.INVALID_TITLE"))
            .andExpect(jsonPath("$.details[0].field_name").value("title"))
            .andExpect(jsonPath("$.details[0].description").value("Video title is invalid"))
            .andExpect(jsonPath("$.details[1].code").value("VIDEO.INVALID_COVER_URL"))
            .andExpect(jsonPath("$.details[1].field_name").value("film_cover_url"))
        verifyNoInteractions(storage, repository, genres)
    }

    @Test
    fun `reversed years implicate both bounds`() {
        mvc.perform(get(path).param("year_from", "2024").param("year_to", "2020"))
            .error(400, "VIDEO.INVALID_REQUEST", "Video request validation failed")
            .andExpect(jsonPath("$.details[0].field_name").value("year_from"))
            .andExpect(jsonPath("$.details[1].field_name").value("year_to"))
        verifyNoInteractions(repository)
    }

    @Test
    fun `video lists preserve default limits and accept arbitrary offsets`() {
        for (url in listOf(path, "$path/new", "$path/teasers")) {
            mvc.perform(get(url)).andExpect(status().isOk)
            mvc.perform(get(url).param("limit", "500").param("offset", "35"))
                .andExpect(status().isOk)
        }

        verify(repository).findPage(OffsetPagination.build(20, 0), null, null)
        verify(repository).findNewestReady(OffsetPagination.build(20, 0))
        verify(repository).findRecentTeaserFilms(OffsetPagination.build(10, 0))
        val clamped = OffsetPagination.build(100, 35)
        verify(repository).findPage(clamped, null, null)
        verify(repository).findNewestReady(clamped)
        verify(repository).findRecentTeaserFilms(clamped)
    }

    @Test
    fun `Spring handles invalid body and UUID`() {
        mvc.perform(post("$path/uploads").contentType(APPLICATION_JSON).content("{"))
            .error(400, "APPLICATION.VALIDATION_FAILED", "Request body is invalid")
        mvc.perform(get("$path/wrong"))
            .error(400, "APPLICATION.VALIDATION_FAILED", "Request validation failed")
            .andExpect(jsonPath("$.details[0].field_name").value("video_id"))
    }

    @Test
    fun `invalid upload part and etag identify exact fields`() {
        whenever(repository.findById(id)).thenReturn(uploadingVideo(id))
        mvc.perform(post("$path/$id/uploads/parts/2"))
            .error(400, "VIDEO.INVALID_PARTS", "Part number must be between 1 and 1")
            .andExpect(jsonPath("$.details[0].code").value("VIDEO.INVALID_PART_NUMBER"))
        mvc.perform(post("$path/$id/uploads/complete").contentType(APPLICATION_JSON)
            .content("""{"parts":[{"part_number":2,"etag":" "}]}"""))
            .error(400, "VIDEO.INVALID_PARTS", "Completed parts must contain every part exactly once and in ascending order")
            .andExpect(jsonPath("$.details[0].field_name").value("parts"))
            .andExpect(jsonPath("$.details[1].field_name").value("parts[0].etag"))
            .andExpect(jsonPath("$.details[1].code").value("VIDEO.EMPTY_ETAG"))
        verifyNoInteractions(storage)
    }

    @Test
    fun `video and genre preserve public not found code`() {
        mvc.perform(get("$path/$id")).error(404, "VIDEO.NOT_FOUND", "Video was not found")
            .andExpect(jsonPath("$.details").isEmpty)
        mvc.perform(delete("/api/v1/genres/$id")).error(404, "VIDEO.NOT_FOUND", "Genre was not found")
            .andExpect(jsonPath("$.details").isEmpty)
    }

    @Test
    fun `invalid genre is reported under name`() {
        mvc.perform(post("/api/v1/genres").contentType(APPLICATION_JSON).content("""{"name":" "}"""))
            .error(400, "VIDEO.INVALID_REQUEST", "Genre name is invalid")
            .andExpect(jsonPath("$.details[0].field_name").value("name"))
        verifyNoInteractions(genres)
    }

    @Test
    fun `deleting video during processing returns conflict`() {
        whenever(repository.findById(id)).thenReturn(uploadingVideo(id).copy(status = VideoStatus.PROCESSING))
        mvc.perform(delete("$path/$id"))
            .error(409, "VIDEO.INVALID_STATE", "Video cannot be deleted while HLS processing is running")
    }

    @Test
    fun `empty playlist returns 422 on playback`() {
        whenever(repository.findById(id)).thenReturn(uploadingVideo(id).copy(status = VideoStatus.READY, hlsManifestObjectKey = "index"))
        whenever(storage.getObject("index")).thenReturn("#EXTM3U".toByteArray())
        mvc.perform(get("$path/$id/playback"))
            .error(422, "VIDEO.PROCESSING_FAILED", "HLS manifest does not contain segments")
    }

    @Test
    fun `storage details are hidden`() {
        whenever(storage.initiateUpload(any(), any())).thenThrow(VideoStorageUnavailableException(IllegalStateException("private")))
        val result = mvc.perform(post("$path/uploads").contentType(APPLICATION_JSON)
            .content("""{"original_name":"a.mp4","content_type":"video/mp4","size_bytes":1}"""))
            .error(502, "VIDEO.STORAGE_UNAVAILABLE", "Video storage is unavailable")
            .andExpect(jsonPath("$.details").isEmpty).andReturn()
        assertFalse("private" in result.response.contentAsString)
    }

    @Test
    fun `unexpected database error returns safe 500`() {
        whenever(genres.save(any())).thenThrow(DataIntegrityViolationException("private"))
        val result = mvc.perform(post("/api/v1/genres").contentType(APPLICATION_JSON).content("""{"name":"Drama"}"""))
            .error(500, "APPLICATION.INTERNAL_ERROR", "Unexpected internal error").andReturn()
        assertFalse("private" in result.response.contentAsString)
    }

    @Test
    fun `reserved cover endpoint returns 501`() {
        mvc.perform(multipart(HttpMethod.PUT, "$path/$id/cover").file("file", byteArrayOf(1)))
            .andExpect(status().isNotImplemented)
    }
}
