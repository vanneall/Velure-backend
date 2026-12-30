package com.points.velurebackend.api.handlers

import com.points.velurebackend.actor.internal.api.generated.ActorApi
import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.auth.internal.api.generated.AuthorizationApi
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import com.points.velurebackend.core.logging.LoggingFilter
import com.points.velurebackend.review.internal.api.generated.ReviewApi
import com.points.velurebackend.video.internal.api.generated.VideoApi
import jakarta.validation.constraints.Min
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestComponent
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.ComponentScan
import org.springframework.core.Ordered
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.http.converter.HttpMessageNotWritableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.RequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.validation.beanvalidation.MethodValidationPostProcessor
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.WebApplicationContext
import org.springframework.web.method.ControllerAdviceBean
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.ErrorResponseException
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.config.annotation.EnableWebMvc
import tools.jackson.databind.json.JsonMapper
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@SpringJUnitWebConfig(ApplicationControllerAdviceTest.WebConfig::class)
class ApplicationControllerAdviceTest {

    @TestConfiguration
    @EnableWebMvc
    @ComponentScan(
        basePackages = ["com.points.velurebackend"],
        useDefaultFilters = false,
        includeFilters = [ComponentScan.Filter(RestControllerAdvice::class)],
    )
    class WebConfig {
        @Bean fun actors() = Actors()
        @Bean fun reviews() = Reviews()
        @Bean fun videos() = Videos()
        @Bean fun auth() = Auth()
        @Bean fun probe() = Probe()

        companion object {
            @Bean
            @JvmStatic
            fun validation() = MethodValidationPostProcessor().apply { setProxyTargetClass(true) }
        }
    }

    // Use the generated request mappings and constraints without starting the database.
    @TestComponent
    class Actors : ActorApi
    @TestComponent
    class Reviews : ReviewApi
    @TestComponent
    class Videos : VideoApi
    @TestComponent
    class Auth : AuthorizationApi

    @TestComponent
    @RestController
    class Probe {
        @GetMapping("/probe/user")
        fun user() = CurrentUserProvider().requireId()

        @GetMapping("/probe")
        fun query(@RequestParam("page_size") @Min(1) size: Int) = size

        @PostMapping("/upload")
        fun upload(@RequestHeader("version") version: Int, @RequestPart("file") file: MultipartFile) = version

        @GetMapping("/bad-request")
        fun badRequest(): String = throw ResponseStatusException(HttpStatus.BAD_REQUEST, "private data")

        @GetMapping("/status/{code}")
        fun status(@PathVariable code: Int): String {
            val exception = ErrorResponseException(HttpStatus.valueOf(code))
            exception.body.detail = "private data"
            if (code == 429 || code == 503) exception.headers.set(HttpHeaders.RETRY_AFTER, "42")
            throw exception
        }

        @GetMapping("/denied")
        fun denied(): String = throw AccessDeniedException("private data")

        @GetMapping("/failure/{kind}")
        fun failure(@PathVariable kind: String): String = when (kind) {
            "null" -> throw NullPointerException("private data")
            "argument" -> throw IllegalArgumentException("private data")
            "write" -> throw HttpMessageNotWritableException("private data")
            else -> error("private data")
        }

        @GetMapping("/invalid-return")
        @Min(1)
        fun invalidReturn() = 0
    }

    private lateinit var mvc: MockMvc
    private val mapper = JsonMapper.builder().build()

    @BeforeEach
    fun setup(@Autowired context: WebApplicationContext) {
        mvc = MockMvcBuilders.webAppContextSetup(context)
            .addFilters<DefaultMockMvcBuilder>(LoggingFilter())
            .build()
    }

    @Test
    fun `validation advice runs strictly after all feature handlers`(@Autowired context: WebApplicationContext) {
        val handlers = ControllerAdviceBean.findAnnotatedBeans(context)
        val fallback = handlers.single { it.beanType == ApplicationControllerAdvice::class.java }
        assertEquals(fallback, handlers.last())
        assertEquals(Ordered.LOWEST_PRECEDENCE, fallback.order)
        assertEquals(setOf(0), handlers.dropLast(1).map { it.order }.toSet())
    }

    @Test
    fun `each advice is scoped to its module or the application root`(@Autowired context: WebApplicationContext) {
        val root = "com.points.velurebackend"
        val handlers = ControllerAdviceBean.findAnnotatedBeans(context)
        for (handler in handlers) {
            val type = requireNotNull(handler.beanType)
            val expected = if (type == ApplicationControllerAdvice::class.java) root
                else "$root.${type.packageName.removePrefix("$root.").substringBefore('.')}"
            val advice = type.getAnnotation(RestControllerAdvice::class.java)
            assertEquals(listOf(expected), advice.basePackages.toList(), type.name)
        }
    }

    @Test
    fun `missing current user keeps the existing response outside auth`() {
        val result = mvc.perform(get("/probe/user"))
            .andExpect(status().isBadRequest)
            .andReturn()
        assertEquals("AUTH.ILLEGAL_ARGUMENT", mapper.readTree(result.response.contentAsString)["code"].asString())
    }

    @Test
    fun `video list pagination rejects values below minimums`() {
        for (url in listOf("/api/v1/videos", "/api/v1/videos/new", "/api/v1/videos/teasers")) {
            assertInvalid(get("$url?limit=0"), "limit")
            assertInvalid(get("$url?offset=-1"), "offset")
        }
    }

    @Test
    fun `invalid path query and model attributes return public field names`() {
        assertInvalid(get("/api/v1/actors/not-a-uuid"), "actor_id")
        assertInvalid(get("/api/v1/videos/not-a-uuid/reviews"), "video_id")
        assertInvalid(get("/api/v1/videos?limit=abc"), "limit")
        assertInvalid(get("/api/v1/actors?offset=abc"), "offset")
        assertInvalid(get("/api/v1/videos/${UUID.randomUUID()}/reviews?offset=abc"), "offset")
        assertInvalid(get("/probe"), "page_size")
        assertInvalid(multipart("/upload"), "version")
        assertInvalid(multipart("/upload").header("version", 1), "file")
    }

    @Test
    fun `both controller validation mechanisms resolve named parameters`() {
        assertInvalid(get("/api/v1/videos?limit=0&year_from=1"), "limit", "year_from")
        assertInvalid(get("/probe?page_size=0"), "page_size")
    }

    @Test
    fun `all invalid body fields are reported without their values`() {
        assertInvalid(post("/v1/api/auth/register").contentType(APPLICATION_JSON).content(
            """{"first_name":"","last_name":" ","email":"invalid","password":"secret","password_confirmation":"abc"}"""
        ), "first_name", "last_name", "email", "password")
        assertInvalid(put("/api/v1/videos/${UUID.randomUUID()}/reviews").contentType(APPLICATION_JSON)
            .content("""{"rating":11}"""), "rating")
    }

    @Test
    fun `missing and unparseable fields use the Jackson path when available`() {
        val path = "/v1/api/auth/login"
        assertInvalid(post(path).contentType(APPLICATION_JSON).content("""{"email":"a@example.org"}"""), "password")
        assertInvalid(post(path).contentType(APPLICATION_JSON).content("""{"email":{},"password":"secret"}"""), "email")
        assertInvalid(post(path).contentType(APPLICATION_JSON).content("{"))
        assertInvalid(post(path).contentType(APPLICATION_JSON))
    }

    @Test
    fun `explicit bad request keeps its status without leaking the reason`() {
        assertInvalid(get("/bad-request"))
    }

    @Test
    fun `only supported Spring statuses receive a safe application response`() {
        val codes = mapOf(
            401 to "AUTH.UNAUTHORIZED",
            403 to "AUTH.FORBIDDEN",
            429 to "APPLICATION.TOO_MANY_REQUESTS",
            500 to "APPLICATION.INTERNAL_ERROR",
            503 to "APPLICATION.SERVICE_UNAVAILABLE",
        )
        for ((statusCode, code) in codes) {
            val response = mvc.perform(get("/status/$statusCode"))
                .andExpect(status().`is`(statusCode))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andReturn().response
            val body = mapper.readTree(response.contentAsString)
            assertEquals(code, body["code"].asString())
            assertEquals(0, body["details"].size())
            assertFalse(response.contentAsString.contains("private data"))
            if (statusCode == 401) assertEquals("Bearer", response.getHeader("WWW-Authenticate"))
            if (statusCode == 429 || statusCode == 503) assertEquals("42", response.getHeader("Retry-After"))
        }
        mvc.perform(get("/status/404")).andExpect(status().isNotFound).andExpect(content().string(""))
        mvc.perform(get("/denied")).andExpect(status().isForbidden)
    }

    @Test
    fun `other Spring errors keep their status and headers`() {
        mvc.perform(post("/probe")).andExpect(status().isMethodNotAllowed).andExpect(header().exists("Allow"))
        mvc.perform(post("/v1/api/auth/login").contentType("text/plain").content("secret"))
            .andExpect(status().isUnsupportedMediaType)
    }

    @Test
    fun `internal errors are not validation failures`() {
        for (path in listOf("/failure/state", "/failure/null", "/failure/argument", "/failure/write", "/invalid-return")) {
            val response = mvc.perform(get(path))
                .andExpect(status().isInternalServerError)
                .andReturn().response.contentAsString
            assertEquals("APPLICATION.INTERNAL_ERROR", mapper.readTree(response)["code"].asString(), path)
            assertFalse(response.contains("private data"))
        }
    }

    private fun assertInvalid(request: RequestBuilder, vararg fields: String) {
        val response = mvc.perform(request)
            .andExpect(status().isBadRequest)
            .andExpect(header().exists("X-Trace-Id"))
            .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
            .andReturn().response.contentAsString

        val json = mapper.readTree(response)
        assertEquals("APPLICATION.VALIDATION_FAILED", json["code"].asString(), response)
        assertEquals(ZoneOffset.UTC, OffsetDateTime.parse(json["timestamp"].asString()!!).offset)
        val names = json["details"].asSequence().map { detail ->
            assertEquals("VALIDATION.FAILED", detail["code"].asString())
            assertFalse(detail["description"].asString().isNullOrBlank())
            detail["field_name"].asString()!!
        }
        assertEquals(fields.sorted(), names.sorted().toList(), response)
        assertFalse(response.contains("secret") || response.contains("private data"))
    }
}
