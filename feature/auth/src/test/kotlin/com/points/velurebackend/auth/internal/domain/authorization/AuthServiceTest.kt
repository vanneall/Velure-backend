package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.AuthTestHelper.authUser
import com.points.velurebackend.auth.internal.AuthTestHelper.userId
import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.domain.jwt.configuration.PasswordProperties
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenType
import com.points.velurebackend.auth.internal.domain.jwt.service.ParsedToken
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AuthServiceTest {

    private val userDatasource = mockk<UserDatasource>()
    private val passwordEncoder = mockk<org.springframework.security.crypto.password.PasswordEncoder>()
    private val jwtService = mockk<JwtService>()
    private val authService = AuthService(
        userDatasource = userDatasource,
        encoder = passwordEncoder,
        jwtService = jwtService,
        passwordProperties = PasswordProperties(minLength = 8),
    )

    init {
        every { userDatasource.existsByEmail(any()) } returns false
        every { passwordEncoder.encode(any()) } returns "password-hash"
        every { jwtService.access(any()) } returns "access-token"
        every { jwtService.refresh(any()) } returns "refresh-token"
    }

    @Test
    fun `register rejects blank first name`() {
        assertFailsWith<IllegalArgumentException> {
            register("   ", "Doe", "john@example.com", "Strong1Pass")
        }

        verify(exactly = 0) { userDatasource.existsByEmail(any()) }
    }

    @Test
    fun `register rejects blank last name`() {
        assertFailsWith<IllegalArgumentException> {
            register("John", "   ", "john@example.com", "Strong1Pass")
        }

        verify(exactly = 0) { userDatasource.existsByEmail(any()) }
    }

    @Test
    fun `register rejects already registered email`() {
        every { userDatasource.existsByEmail("john@example.com") } returns true

        assertFailsWith<IllegalArgumentException> {
            register("John", "Doe", "JOHN@example.com", "Strong1Pass")
        }
    }

    @Test
    fun `register rejects password shorter than configured minimum`() {
        assertFailsWith<IllegalArgumentException> {
            register("John", "Doe", "john@example.com", "Short1")
        }
    }

    @Test
    fun `register rejects password without uppercase letter`() {
        assertFailsWith<IllegalArgumentException> {
            register("John", "Doe", "john@example.com", "lowercase1")
        }
    }

    @Test
    fun `register rejects password without digit`() {
        assertFailsWith<IllegalArgumentException> {
            register("John", "Doe", "john@example.com", "NoDigitsPassword")
        }
    }

    @Test
    fun `register trims values and returns tokens`() {
        every { userDatasource.existsByEmail("john@example.com") } returns false
        val savedInput = slot<RegistrationInput>()
        every {
            userDatasource.createUser(input = capture(savedInput), passwordHash = "password-hash")
        } returns userId

        val result = register(
            " John ",
            " Doe ",
            " JOHN@example.com ",
            "Strong1Pass"
        )

        assertEquals("access-token", result.accessToken)
        assertEquals("refresh-token", result.refreshToken)
        assertEquals("John", savedInput.captured.firstName)
        assertEquals("Doe", savedInput.captured.lastName)
        assertEquals("john@example.com", savedInput.captured.email)
        assertEquals("Strong1Pass", savedInput.captured.password)
    }

    @Test
    fun `login rejects unknown email`() {
        every { userDatasource.findByEmail("john@example.com") } returns null

        assertFailsWith<IllegalArgumentException> {
            login("john@example.com", "Strong1Pass")
        }
    }

    @Test
    fun `login rejects locked account`() {
        val authenticatedUser = authUser(lockedUntil = Instant.now().plusSeconds(60))
        every { userDatasource.findByEmail("john@example.com") } returns authenticatedUser

        assertFailsWith<IllegalArgumentException> {
            login("john@example.com", "Strong1Pass")
        }

        verify(exactly = 0) { passwordEncoder.matches(any(), any()) }
    }

    @Test
    fun `login increments failed attempts`() {
        val authenticatedUser = authUser()
        every { userDatasource.findByEmail("john@example.com") } returns authenticatedUser
        every { passwordEncoder.matches("wrong", authenticatedUser.passwordHash) } returns false
        every { userDatasource.recordFailedLoginAttempt(userId, 5, any()) } returns true

        assertFailsWith<IllegalArgumentException> {
            login("john@example.com", "wrong")
        }

        verify { userDatasource.recordFailedLoginAttempt(userId, 5, any()) }
    }

    @Test
    fun `login locks account after fifth failed attempt`() {
        val authenticatedUser = authUser()
        every { userDatasource.findByEmail("john@example.com") } returns authenticatedUser
        every { passwordEncoder.matches("wrong", authenticatedUser.passwordHash) } returns false
        every { userDatasource.recordFailedLoginAttempt(userId, 5, any()) } returns true

        assertFailsWith<IllegalArgumentException> {
            login("john@example.com", "wrong")
        }

        verify { userDatasource.recordFailedLoginAttempt(userId, 5, any()) }
    }

    @Test
    fun `login resets failed attempts and returns tokens`() {
        val authenticatedUser = authUser()
        every { userDatasource.findByEmail("john@example.com") } returns authenticatedUser
        every { passwordEncoder.matches("Strong1Pass", authenticatedUser.passwordHash) } returns true
        every { userDatasource.resetLoginState(userId) } returns true

        val result = login("john@example.com", "Strong1Pass")

        assertEquals("access-token", result.accessToken)
        verify { userDatasource.resetLoginState(userId) }
    }

    @Test
    fun `refresh rejects access token`() {
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.ACCESS, 0)

        assertFailsWith<IllegalArgumentException> {
            authService.refresh("token")
        }
    }

    @Test
    fun `refresh rejects revoked token`() {
        val authenticatedUser = authUser(tokenVersion = 2)
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.REFRESH, 1)
        every { userDatasource.findTokenVersionById(userId) } returns authenticatedUser.tokenVersion

        assertFailsWith<IllegalArgumentException> {
            authService.refresh("token")
        }
    }

    @Test
    fun `refresh returns new tokens`() {
        val authenticatedUser = authUser(tokenVersion = 2)
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.REFRESH, 2)
        every { userDatasource.findTokenVersionById(userId) } returns authenticatedUser.tokenVersion

        val result = authService.refresh("token")

        assertEquals("access-token", result.accessToken)
        assertEquals("refresh-token", result.refreshToken)
    }

    @Test
    fun `refresh rejects missing user`() {
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.REFRESH, 0)
        every { userDatasource.findTokenVersionById(userId) } returns null

        assertFailsWith<IllegalArgumentException> {
            authService.refresh("token")
        }
    }

    @Test
    fun `logout increments token version`() {
        every { userDatasource.incrementTokenVersion(userId) } returns true

        authService.logout(userId)

        verify { userDatasource.incrementTokenVersion(userId) }
    }

    @Test
    fun `delete rejects invalid password`() {
        val authenticatedUser = authUser()
        every { userDatasource.findPasswordHashById(userId) } returns authenticatedUser.passwordHash
        every { passwordEncoder.matches("wrong", authenticatedUser.passwordHash) } returns false

        assertFailsWith<IllegalArgumentException> {
            deleteAccount(userId, "wrong")
        }
    }

    @Test
    fun `delete removes user with valid password`() {
        val authenticatedUser = authUser()
        every { userDatasource.findPasswordHashById(userId) } returns authenticatedUser.passwordHash
        every { passwordEncoder.matches("Strong1Pass", authenticatedUser.passwordHash) } returns true
        every { userDatasource.deleteUserById(userId) } returns true

        deleteAccount(userId, "Strong1Pass")

        verify { userDatasource.deleteUserById(userId) }
    }

    private fun register(firstName: String, lastName: String, email: String, password: String) =
        authService.register(
            RegistrationInput(
                firstName = firstName,
                lastName = lastName,
                email = email,
                password = password,
            )
        )

    private fun login(email: String, password: String) =
        authService.login(LoginInput(email = email, password = password))

    private fun deleteAccount(userId: java.util.UUID, password: String) =
        authService.delete(DeleteAccountInput(userId = userId, password = password))
}
