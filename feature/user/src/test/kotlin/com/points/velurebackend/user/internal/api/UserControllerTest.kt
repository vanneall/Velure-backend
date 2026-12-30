package com.points.velurebackend.user.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserRatingsPage
import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.user.internal.api.controllers.UserProfileController
import com.points.velurebackend.user.internal.api.controllers.UserRatingStatisticsController
import com.points.velurebackend.user.internal.api.handlers.UserControllerAdvice
import com.points.velurebackend.user.internal.data.ProfileImageStorage
import com.points.velurebackend.user.internal.data.UserProfileDatasource
import com.points.velurebackend.user.internal.data.UserProfileUpdateResult
import com.points.velurebackend.user.internal.domain.services.UserProfileService
import com.points.velurebackend.user.internal.domain.services.UserRatingStatisticsService
import com.points.velurebackend.user.internal.domain.services.UserValidator
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.hamcrest.Matchers.containsInAnyOrder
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
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.multipart.MaxUploadSizeExceededException
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule

class UserControllerTest {
    private val id = UUID.randomUUID()
    private val currentUser = mock<CurrentUserProvider>()
    private val datasource = mock<UserProfileDatasource>()
    private val storage = mock<ProfileImageStorage>()
    private val reviews = mock<ReviewRegistry>()
    private val profiles = UserProfileService(datasource, storage, reviews, UserValidator())
    private val statistics = UserRatingStatisticsService(reviews, mock())
    private val path = "/api/v1/profile"
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        whenever(currentUser.requireId()).thenReturn(id)
        val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
        mvc = MockMvcBuilders.standaloneSetup(
            UserProfileController(profiles, currentUser),
            UserRatingStatisticsController(statistics, currentUser),
        ).setControllerAdvice(UserControllerAdvice(), ApplicationControllerAdvice())
            .setMessageConverters(JacksonJsonHttpMessageConverter(mapper))
            .build()
    }

    private fun update(body: String = """{"first_name":"Jane","last_name":"Doe","email":"j@example.org"}""") =
        mvc.perform(put(path).contentType(APPLICATION_JSON).content(body))

    @Test
    fun `missing user returns 404 for profile and image removal`() {
        for (request in listOf(get(path), delete("$path/avatar"), delete("$path/wallpaper"))) {
            mvc.perform(request)
                .andExpect(status().isNotFound)
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("USER.USER_NOT_FOUND"))
                .andExpect(jsonPath("$.description").value("User was not found"))
                .andExpect(jsonPath("$.details").isEmpty)
                .andExpect(jsonPath("$.timestamp").value(endsWith("Z")))
        }
    }

    @Test
    fun `email conflict returns 409`() {
        whenever(datasource.updateProfile(any())).thenReturn(UserProfileUpdateResult.EmailAlreadyExists)
        update().andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("USER.EMAIL_ALREADY_EXISTS"))
            .andExpect(jsonPath("$.description").value("Email is already used by another account"))
            .andExpect(jsonPath("$.details").isEmpty)
    }

    @Test
    fun `unrelated integrity failure returns safe 500`() {
        whenever(datasource.updateProfile(any())).thenThrow(DataIntegrityViolationException("database details"))
        val result = update().andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.code").value("APPLICATION.INTERNAL_ERROR"))
            .andExpect(jsonPath("$.description").value("Unexpected internal error"))
            .andReturn()
        assertFalse("database details" in result.response.contentAsString)
    }

    @Test
    fun `invalid body and bean constraints use application validation`() {
        update("{").andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.description").value("Request body is invalid"))
        update("""{"first_name":" ","last_name":"","email":"bad"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details.length()").value(3))
            .andExpect(jsonPath("$.details[*].field_name").value(containsInAnyOrder("first_name", "last_name", "email")))
        verifyNoInteractions(datasource)
    }

    @Test
    fun `domain validation reports email without a dot in its domain`() {
        update("""{"first_name":"Jane","last_name":"Doe","email":"a@b"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("USER.INVALID_PROFILE"))
            .andExpect(jsonPath("$.details[0].code").value("USER.INVALID_EMAIL"))
            .andExpect(jsonPath("$.details[0].field_name").value("email"))
        verifyNoInteractions(datasource)
    }

    @Test
    fun `invalid image URLs identify the url field`() {
        for (kind in listOf("avatar", "wallpaper")) {
            mvc.perform(put("$path/$kind/url").contentType(APPLICATION_JSON).content("""{"url":"ftp://a"}"""))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("USER.INVALID_PROFILE"))
                .andExpect(jsonPath("$.details[0].code").value("USER.INVALID_IMAGE_HOST_OR_SCHEME"))
                .andExpect(jsonPath("$.details[0].field_name").value("url"))
        }
        verifyNoInteractions(datasource, storage)
    }

    @Test
    fun `file validation includes both type and size errors`() {
        for (kind in listOf("avatar", "wallpaper")) {
            mvc.perform(multipart(HttpMethod.PUT, "$path/$kind").file("file", byteArrayOf()))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("USER.INVALID_PROFILE"))
                .andExpect(jsonPath("$.description").value("Profile validation failed"))
                .andExpect(jsonPath("$.details.length()").value(2))
                .andExpect(jsonPath("$.details[0].code").value("USER.UNSUPPORTED_IMAGE_TYPE"))
                .andExpect(jsonPath("$.details[1].code").value("USER.EMPTY_IMAGE"))
                .andExpect(jsonPath("$.details[1].field_name").value("file"))
        }
        verifyNoInteractions(datasource, storage)
    }

    @Test
    fun `missing file uses Spring validation`() {
        mvc.perform(multipart(HttpMethod.PUT, "$path/avatar"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details[0].field_name").value("file"))
    }

    @Test
    fun `oversized image and Spring upload limit return 413`() {
        val file = MockMultipartFile("file", "a.png", "image/png", ByteArray(10 * 1024 * 1024 + 1))
        mvc.perform(multipart(HttpMethod.PUT, "$path/avatar").file(file))
            .andExpect(status().`is`(413))
            .andExpect(jsonPath("$.code").value("USER.INVALID_PROFILE"))
            .andExpect(jsonPath("$.details[0].code").value("USER.IMAGE_TOO_LARGE"))
        val response = UserControllerAdvice().handleUploadLimit(MaxUploadSizeExceededException(10L))
        assertEquals(413, response.statusCode.value())
        assertEquals("USER.INVALID_PROFILE", response.body?.code)
        verifyNoInteractions(datasource, storage)
    }

    @Test
    fun `profile lists default to twenty items and clamp excessive limits`() {
        val defaults = OffsetPagination.build(20, 0)
        val clamped = OffsetPagination.build(100, 35)
        whenever(reviews.getUserRatings(id, defaults)).thenReturn(UserRatingsPage(emptyList()))
        whenever(reviews.getUserRatings(id, clamped)).thenReturn(UserRatingsPage(emptyList()))

        for (list in listOf("reviews", "ratings")) {
            mvc.perform(get("$path/$list")).andExpect(status().isOk)
            mvc.perform(get("$path/$list").param("limit", "500").param("offset", "35"))
                .andExpect(status().isOk)
        }
        for (pagination in listOf(defaults, clamped)) {
            verify(reviews).getUserReviewDetails(id, pagination)
            verify(reviews).getUserRatings(id, pagination)
        }
    }

    @Test
    fun `invalid pagination fails before registry`() {
        for (list in listOf("reviews", "ratings")) {
            for ((field, value) in listOf("limit" to "0", "limit" to "-1", "offset" to "-1", "limit" to "wrong", "offset" to "wrong")) {
                mvc.perform(get("$path/$list").param(field, value))
                    .andExpect(status().isBadRequest)
                    .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.details[0].field_name").value(field))
            }
        }
        verifyNoInteractions(reviews)
    }
}
