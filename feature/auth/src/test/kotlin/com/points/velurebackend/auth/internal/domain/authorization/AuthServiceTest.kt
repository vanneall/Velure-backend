package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.AuthTestHelper.user
import com.points.velurebackend.auth.internal.AuthTestHelper.userId
import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.auth.internal.data.UserEntity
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
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AuthServiceTest {

    private val usersRepository = mockk<UserRepository>()
    private val passwordEncoder = mockk<org.springframework.security.crypto.password.PasswordEncoder>()
    private val jwtService = mockk<JwtService>()
    private val authService = AuthService(
        usersRepository = usersRepository,
        encoder = passwordEncoder,
        jwtService = jwtService,
        passwordProperties = PasswordProperties(minLength = 8),
    )

    init {
        every { usersRepository.existsByEmail(any()) } returns false
        every { passwordEncoder.encode(any()) } returns "password-hash"
        every { jwtService.access(any()) } returns "access-token"
        every { jwtService.refresh(any()) } returns "refresh-token"
    }

    @Test
    fun `register rejects blank first name`() {
        assertFailsWith<IllegalArgumentException> {
            authService.register("   ", "Doe", "john@example.com", "Strong1Pass")
        }

        verify(exactly = 0) { usersRepository.existsByEmail(any()) }
    }

    @Test
    fun `register rejects blank last name`() {
        assertFailsWith<IllegalArgumentException> {
            authService.register("John", "   ", "john@example.com", "Strong1Pass")
        }

        verify(exactly = 0) { usersRepository.existsByEmail(any()) }
    }

    @Test
    fun `register rejects already registered email`() {
        every { usersRepository.existsByEmail("john@example.com") } returns true

        assertFailsWith<IllegalArgumentException> {
            authService.register("John", "Doe", "JOHN@example.com", "Strong1Pass")
        }
    }

    @Test
    fun `register rejects password shorter than configured minimum`() {
        assertFailsWith<IllegalArgumentException> {
            authService.register("John", "Doe", "john@example.com", "Short1")
        }
    }

    @Test
    fun `register rejects password without uppercase letter`() {
        assertFailsWith<IllegalArgumentException> {
            authService.register("John", "Doe", "john@example.com", "lowercase1")
        }
    }

    @Test
    fun `register rejects password without digit`() {
        assertFailsWith<IllegalArgumentException> {
            authService.register("John", "Doe", "john@example.com", "NoDigitsPassword")
        }
    }

    @Test
    fun `register trims values and returns tokens`() {
        every { usersRepository.existsByEmail("john@example.com") } returns false
        every { usersRepository.save(any()) } answers {
            firstArg<UserEntity>().apply { id = userId }
        }
        val savedUser = slot<UserEntity>()

        val result = authService.register(
            " John ",
            " Doe ",
            " JOHN@example.com ",
            "Strong1Pass"
        )

        assertEquals("access-token", result.accessToken)
        assertEquals("refresh-token", result.refreshToken)
        verify { usersRepository.save(capture(savedUser)) }
        assertEquals(userId, savedUser.captured.id)
        assertEquals("John", savedUser.captured.firstName)
        assertEquals("Doe", savedUser.captured.lastName)
        assertEquals("john@example.com", savedUser.captured.email)
        assertEquals("password-hash", savedUser.captured.passwordHash)
    }

    @Test
    fun `login rejects unknown email`() {
        every { usersRepository.findByEmail("john@example.com") } returns null

        assertFailsWith<IllegalArgumentException> {
            authService.login("john@example.com", "Strong1Pass")
        }
    }

    @Test
    fun `login rejects locked account`() {
        val authenticatedUser = user(lockedUntil = Instant.now().plusSeconds(60))
        every { usersRepository.findByEmail(authenticatedUser.email) } returns authenticatedUser

        assertFailsWith<IllegalArgumentException> {
            authService.login(authenticatedUser.email, "Strong1Pass")
        }

        verify(exactly = 0) { passwordEncoder.matches(any(), any()) }
    }

    @Test
    fun `login increments failed attempts`() {
        val authenticatedUser = user(failedLoginAttempts = 1)
        every { usersRepository.findByEmail(authenticatedUser.email) } returns authenticatedUser
        every { passwordEncoder.matches("wrong", authenticatedUser.passwordHash) } returns false
        every { usersRepository.save(authenticatedUser) } returns authenticatedUser

        assertFailsWith<IllegalArgumentException> {
            authService.login(authenticatedUser.email, "wrong")
        }

        assertEquals(2, authenticatedUser.failedLoginAttempts)
        verify { usersRepository.save(authenticatedUser) }
    }

    @Test
    fun `login locks account after fifth failed attempt`() {
        val authenticatedUser = user(failedLoginAttempts = 4)
        every { usersRepository.findByEmail(authenticatedUser.email) } returns authenticatedUser
        every { passwordEncoder.matches("wrong", authenticatedUser.passwordHash) } returns false
        every { usersRepository.save(authenticatedUser) } returns authenticatedUser

        assertFailsWith<IllegalArgumentException> {
            authService.login(authenticatedUser.email, "wrong")
        }

        assertEquals(0, authenticatedUser.failedLoginAttempts)
        assert(authenticatedUser.lockedUntil?.isAfter(Instant.now()) == true)
        verify { usersRepository.save(authenticatedUser) }
    }

    @Test
    fun `login resets failed attempts and returns tokens`() {
        val authenticatedUser = user(failedLoginAttempts = 3)
        every { usersRepository.findByEmail(authenticatedUser.email) } returns authenticatedUser
        every { passwordEncoder.matches("Strong1Pass", authenticatedUser.passwordHash) } returns true
        every { usersRepository.save(authenticatedUser) } returns authenticatedUser

        val result = authService.login(authenticatedUser.email, "Strong1Pass")

        assertEquals(0, authenticatedUser.failedLoginAttempts)
        assertEquals(null, authenticatedUser.lockedUntil)
        assertEquals("access-token", result.accessToken)
        verify { usersRepository.save(authenticatedUser) }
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
        val authenticatedUser = user(tokenVersion = 2)
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.REFRESH, 1)
        every { usersRepository.findById(userId) } returns Optional.of(authenticatedUser)

        assertFailsWith<IllegalArgumentException> {
            authService.refresh("token")
        }
    }

    @Test
    fun `refresh returns new tokens`() {
        val authenticatedUser = user(tokenVersion = 2)
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.REFRESH, 2)
        every { usersRepository.findById(userId) } returns Optional.of(authenticatedUser)

        val result = authService.refresh("token")

        assertEquals("access-token", result.accessToken)
        assertEquals("refresh-token", result.refreshToken)
    }

    @Test
    fun `refresh rejects missing user`() {
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.REFRESH, 0)
        every { usersRepository.findById(userId) } returns Optional.empty()

        assertFailsWith<IllegalArgumentException> {
            authService.refresh("token")
        }
    }

    @Test
    fun `logout increments token version`() {
        val authenticatedUser = user(tokenVersion = 4)
        every { usersRepository.findById(userId) } returns Optional.of(authenticatedUser)
        every { usersRepository.save(authenticatedUser) } returns authenticatedUser

        authService.logout(userId)

        assertEquals(5, authenticatedUser.tokenVersion)
        verify { usersRepository.save(authenticatedUser) }
    }

    @Test
    fun `delete rejects invalid password`() {
        val authenticatedUser = user()
        every { usersRepository.findById(userId) } returns Optional.of(authenticatedUser)
        every { passwordEncoder.matches("wrong", authenticatedUser.passwordHash) } returns false

        assertFailsWith<IllegalArgumentException> {
            authService.delete(userId, "wrong")
        }
    }

    @Test
    fun `delete removes user with valid password`() {
        val authenticatedUser = user()
        every { usersRepository.findById(userId) } returns Optional.of(authenticatedUser)
        every { passwordEncoder.matches("Strong1Pass", authenticatedUser.passwordHash) } returns true
        every { usersRepository.delete(authenticatedUser) } just runs

        authService.delete(userId, "Strong1Pass")

        verify { usersRepository.delete(authenticatedUser) }
    }
}
