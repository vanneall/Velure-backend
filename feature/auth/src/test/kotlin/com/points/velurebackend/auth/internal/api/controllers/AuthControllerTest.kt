package com.points.velurebackend.auth.internal.api.controllers

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.auth.internal.domain.authorization.AuthService
import com.points.velurebackend.auth.internal.domain.authorization.DeleteAccountInput
import com.points.velurebackend.auth.internal.domain.authorization.LoginInput
import com.points.velurebackend.auth.internal.domain.authorization.RegistrationInput
import com.points.velurebackend.auth.internal.domain.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import com.points.velurebackend.auth.internal.domain.jwt.service.TokenPair
import com.points.velurebackend.auth.internal.api.generated.model.DeleteAccountRequest
import com.points.velurebackend.auth.internal.api.generated.model.LoginRequest
import com.points.velurebackend.auth.internal.api.generated.model.RefreshRequest
import com.points.velurebackend.auth.internal.api.generated.model.RegisterRequest
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder

class AuthControllerTest {

    private val authService = mockk<AuthService>()
    private val controller = AuthController(authService, CurrentUserProvider())
    private val userId = UUID.randomUUID()

    @AfterTest
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `register returns created token response`() {
        every { authService.register(RegistrationInput("John", "Doe", "john@example.com", "Strong1Pass")) } returns tokenPair()

        val response = controller.postApiAuthRegister(
            RegisterRequest(
                firstName = "John",
                lastName = "Doe",
                email = "john@example.com",
                password = "Strong1Pass",
                passwordConfirmation = "Strong1Pass",
            )
        )

        assertEquals(201, response.statusCode.value())
        assertEquals("access-token", response.body?.accessToken)
        assertEquals("refresh-token", response.body?.refreshToken)
        verify { authService.register(RegistrationInput("John", "Doe", "john@example.com", "Strong1Pass")) }
    }

    @Test
    fun `register rejects mismatched passwords`() {
        val exception = assertFailsWith<AuthException> {
            controller.postApiAuthRegister(
                RegisterRequest(
                    firstName = "John",
                    lastName = "Doe",
                    email = "john@example.com",
                    password = "Strong1Pass",
                    passwordConfirmation = "Other1Pass",
                )
            )
        }

        assertEquals(AuthErrorCode.PASSWORDS_DO_NOT_MATCH, exception.errorCode)
        verify(exactly = 0) { authService.register(any()) }
    }

    @Test
    fun `login returns token response`() {
        every { authService.login(LoginInput("john@example.com", "Strong1Pass")) } returns tokenPair()

        val response = controller.postApiAuthLogin(
            LoginRequest(email = "john@example.com", password = "Strong1Pass")
        )

        assertEquals(200, response.statusCode.value())
        assertEquals("access-token", response.body?.accessToken)
    }

    @Test
    fun `refresh returns token response`() {
        every { authService.refresh("refresh-token") } returns tokenPair()

        val response = controller.postApiAuthRefresh(RefreshRequest(refreshToken = "refresh-token"))

        assertEquals(200, response.statusCode.value())
        assertEquals("refresh-token", response.body?.refreshToken)
    }

    @Test
    fun `logout delegates current user`() {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(userId, null, emptyList())
        every { authService.logout(userId) } just runs

        val response = controller.postApiAuthLogout()

        assertEquals(204, response.statusCode.value())
        verify { authService.logout(userId) }
    }

    @Test
    fun `delete delegates current user and password`() {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(userId, null, emptyList())
        every { authService.delete(DeleteAccountInput(userId, "Strong1Pass")) } just runs

        val response = controller.deleteApiAuthAccount(
            DeleteAccountRequest(password = "Strong1Pass")
        )

        assertEquals(204, response.statusCode.value())
        verify { authService.delete(DeleteAccountInput(userId, "Strong1Pass")) }
    }

    @Test
    fun `logout rejects missing authentication`() {
        SecurityContextHolder.clearContext()

        val exception = assertFailsWith<IllegalArgumentException> {
            controller.postApiAuthLogout()
        }

        assertEquals("Authentication required", exception.message)
    }

    private fun tokenPair() = TokenPair(
        accessToken = "access-token",
        refreshToken = "refresh-token",
    )
}
