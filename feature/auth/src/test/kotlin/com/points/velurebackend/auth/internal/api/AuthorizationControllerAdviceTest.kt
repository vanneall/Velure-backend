package com.points.velurebackend.auth.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.auth.internal.AuthTestHelper.authValidator
import com.points.velurebackend.auth.internal.api.controllers.AuthController
import com.points.velurebackend.auth.internal.domain.authorization.AuthService
import com.points.velurebackend.auth.internal.errors.EmailAlreadyExistsException
import com.points.velurebackend.auth.internal.errors.InvalidCredentialsException
import com.points.velurebackend.auth.internal.errors.InvalidRefreshTokenException
import com.points.velurebackend.auth.internal.errors.InvalidSessionException
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFalse

class AuthorizationControllerAdviceTest {
    private val service = mockk<AuthService>()
    private val currentUser = mockk<CurrentUserProvider>()
    private val validator = authValidator()
    private val mvc = MockMvcBuilders.standaloneSetup(AuthController(service, currentUser))
        .setControllerAdvice(AuthorizationControllerAdvice(), ApplicationControllerAdvice())
        .build()

    @Test
    fun `Spring handles invalid registration fields before service invocation`() {
        register("""{"first_name":"","last_name":" ","email":"invalid","password":"weak","password_confirmation":"secret"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details.length()").value(4))
        verify(exactly = 0) { service.register(any()) }
    }

    @Test
    fun `schema violations use the common field code before registration`() {
        val requests = mapOf(
            "first_name" to request().replace("John", " "),
            "last_name" to request().replace("Doe", ""),
            "email" to request().replace("john@example.com", "invalid"),
            "password" to request(password = "Short1"),
            "password_confirmation" to request(confirmation = ""),
        )
        for ((field, body) in requests) {
            register(body)
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
                .andExpect(jsonPath("$.description").value("Request validation failed"))
                .andExpect(jsonPath("$.details.length()").value(1))
                .andExpect(jsonPath("$.details[0].code").value("VALIDATION.FAILED"))
                .andExpect(jsonPath("$.details[0].field_name").value(field))
                .andExpect(jsonPath("$.details[0].description").value("Field $field is invalid"))
        }
        verify(exactly = 0) { service.register(any()) }
    }

    @Test
    fun `password meeting schema minimum can fail a higher configured minimum`() {
        val stricterValidator = authValidator(minLength = 12)
        every { service.register(any()) } answers {
            stricterValidator.validate(firstArg())
            error("Expected password length violation")
        }

        register(request(password = "Strong1Pass"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("AUTH.PASSWORD_TOO_SHORT"))
            .andExpect(jsonPath("$.description").value("Password must contain at least 12 characters"))
            .andExpect(jsonPath("$.details[0].field_name").value("password"))
            .andExpect(jsonPath("$.details[0].code").value("AUTH.PASSWORD_TOO_SHORT"))
    }

    @Test
    fun `multiple domain rules reach the client without rejected values`() {
        every { service.register(any()) } answers {
            validator.validate(firstArg())
            error("Expected invalid registration")
        }
        val result = register(request("lowercase", "secret"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("AUTH.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details.length()").value(3))
            .andExpect(jsonPath("$.details[0].code").value("AUTH.PASSWORD_UPPERCASE_REQUIRED"))
            .andExpect(jsonPath("$.details[1].code").value("AUTH.PASSWORD_DIGIT_REQUIRED"))
            .andExpect(jsonPath("$.details[2].field_name").value("password_confirmation"))
            .andReturn()
        assertFalse(result.response.contentAsString.contains("secret"))
        assertFalse(result.response.contentAsString.contains("lowercase"))
    }

    @Test
    fun `single domain violation returns the precise code and field`() {
        every { service.register(any()) } answers {
            validator.validate(firstArg())
            error("Expected invalid confirmation")
        }

        register(request(confirmation = "Different"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("AUTH.PASSWORDS_DO_NOT_MATCH"))
            .andExpect(jsonPath("$.details[0].field_name").value("password_confirmation"))
            .andExpect(jsonPath("$.details[0].description").value("Passwords do not match"))
    }

    @Test
    fun `duplicate email returns conflict without storage details`() {
        every { service.register(any()) } throws EmailAlreadyExistsException(IllegalStateException("private"))
        val result = register(request())
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("AUTH.EMAIL_ALREADY_EXISTS"))
            .andExpect(jsonPath("$.description").value("Email is already registered"))
            .andExpect(jsonPath("$.details").isEmpty)
            .andExpect(jsonPath("$.timestamp").exists())
            .andReturn()
        assertFalse(result.response.contentAsString.contains("private"))
    }

    @Test
    fun `login rejection returns unauthorized`() {
        every { service.login(any()) } throws InvalidCredentialsException()
        unauthorized("login", """{"email":"john@example.com","password":"wrong"}""", "AUTH.INVALID_CREDENTIALS")
            .andExpect(jsonPath("$.description").value("Invalid credentials"))
    }

    @Test
    fun `wrong account deletion password returns invalid credentials`() {
        every { currentUser.idOrNull() } returns UUID.randomUUID()
        every { service.delete(any()) } throws InvalidCredentialsException()

        mvc.perform(delete("/v1/api/auth/account").contentType(APPLICATION_JSON).content("""{"password":"wrong"}"""))
            .andExpect(status().isUnauthorized)
            .andExpect(header().string("WWW-Authenticate", "Bearer"))
            .andExpect(jsonPath("$.code").value("AUTH.INVALID_CREDENTIALS"))
            .andExpect(jsonPath("$.description").value("Invalid credentials"))
            .andExpect(jsonPath("$.details").isEmpty)
    }

    @Test
    fun `refresh rejection hides parser details`() {
        every { service.refresh(any()) } throws InvalidRefreshTokenException(IllegalArgumentException("private"))
        val result = unauthorized("refresh", """{"refresh_token":"bad"}""", "AUTH.TOKEN_INVALID")
            .andExpect(jsonPath("$.description").value("Invalid refresh token"))
            .andReturn()
        assertFalse(result.response.contentAsString.contains("private"))
    }

    @Test
    fun `logout and account deletion report missing authentication before invoking service`() {
        every { currentUser.idOrNull() } returns null

        unauthorized("logout", "", "AUTH.UNAUTHORIZED")
        mvc.perform(delete("/v1/api/auth/account").contentType(APPLICATION_JSON).content("""{"password":"secret"}"""))
            .andExpect(status().isUnauthorized)
            .andExpect(header().string("WWW-Authenticate", "Bearer"))
            .andExpect(jsonPath("$.code").value("AUTH.UNAUTHORIZED"))
        verify(exactly = 0) { service.logout(any()) }
        verify(exactly = 0) { service.delete(any()) }
    }

    @Test
    fun `missing session returns unauthorized`() {
        every { currentUser.idOrNull() } returns UUID.randomUUID()
        every { service.logout(any()) } throws InvalidSessionException()
        unauthorized("logout", "", "AUTH.UNAUTHORIZED")
    }

    @Test
    fun `non registration validation stays with the common handler`() {
        mvc.perform(post("/v1/api/auth/login").contentType(APPLICATION_JSON)
            .content("""{"email":"invalid","password":"password"}"""))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("APPLICATION.VALIDATION_FAILED"))
            .andExpect(jsonPath("$.details[0].field_name").value("email"))
    }

    private fun unauthorized(path: String, body: String, code: String) =
        mvc.perform(post("/v1/api/auth/$path").contentType(APPLICATION_JSON).content(body))
            .andExpect(status().isUnauthorized)
            .andExpect(header().string("WWW-Authenticate", "Bearer"))
            .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
            .andExpect(jsonPath("$.code").value(code))
            .andExpect(jsonPath("$.details").isEmpty)

    private fun register(body: String) =
        mvc.perform(post("/v1/api/auth/register").contentType(APPLICATION_JSON).content(body))

    private fun request(password: String = "Strong1Pass", confirmation: String = password) = """
        {"first_name":"John","last_name":"Doe","email":"john@example.com",
         "password":"$password","password_confirmation":"$confirmation"}
    """.trimIndent()
}
