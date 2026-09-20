package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenType
import com.points.velurebackend.auth.internal.domain.jwt.configuration.PasswordProperties
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.auth.internal.domain.jwt.service.ParsedToken
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Instant
import java.util.Optional
import java.util.UUID
import kotlin.test.assertEquals

class AuthServiceTest {

    private val usersRepository: UserRepository = mock()
    private val passwordEncoder: PasswordEncoder = mock()
    private val jwtService: JwtService = mock()
    private val passwordProperties = PasswordProperties(minLength = 8)

    private val authService = AuthService(
        usersRepository = usersRepository,
        encoder = passwordEncoder,
        jwtService = jwtService,
        passwordProperties = passwordProperties
    )

    @BeforeEach
    fun setUp() {
        whenever(passwordEncoder.encode(any())).thenReturn("password-hash")
        whenever(jwtService.access(any())).thenReturn("access-token")
        whenever(jwtService.refresh(any())).thenReturn("refresh-token")
    }

    @Test
    fun `register rejects blank first name`() {
        assertThrows<IllegalArgumentException> {
            authService.register("   ", "Doe", "john@example.com", "Strong1Pass")
        }

        verifyNoInteractions(usersRepository)
    }

    @Test
    fun `register rejects blank last name`() {
        assertThrows<IllegalArgumentException> {
            authService.register("John", "   ", "john@example.com", "Strong1Pass")
        }

        verifyNoInteractions(usersRepository)
    }

    @Test
    fun `register rejects already registered email`() {
        whenever(usersRepository.existsByEmail("john@example.com")).thenReturn(true)

        assertThrows<IllegalArgumentException> {
            authService.register("John", "Doe", "JOHN@example.com", "Strong1Pass")
        }
    }

    @Test
    fun `register rejects password shorter than configured minimum`() {
        assertThrows<IllegalArgumentException> {
            authService.register("John", "Doe", "john@example.com", "Short1")
        }
    }

    @Test
    fun `register rejects password without uppercase letter`() {
        assertThrows<IllegalArgumentException> {
            authService.register("John", "Doe", "john@example.com", "lowercase1")
        }
    }

    @Test
    fun `register rejects password without digit`() {
        assertThrows<IllegalArgumentException> {
            authService.register("John", "Doe", "john@example.com", "NoDigitsPassword")
        }
    }

    @Test
    fun `register trims values and returns tokens`() {
        whenever(usersRepository.existsByEmail("john@example.com")).thenReturn(false)
        whenever(usersRepository.save(any())).thenAnswer { invocation ->
            invocation.getArgument<UserEntity>(0).apply { id = USER_ID }
        }

        val result = authService.register(
            " John ",
            " Doe ",
            " JOHN@example.com ",
            "Strong1Pass"
        )

        assertEquals("access-token", result.accessToken)
        assertEquals("refresh-token", result.refreshToken)
        val savedUser = argumentCaptor<UserEntity>()

        verify(usersRepository).save(savedUser.capture())

        assertEquals(USER_ID, savedUser.firstValue.id)
        assertEquals("John", savedUser.firstValue.firstName)
        assertEquals("Doe", savedUser.firstValue.lastName)
        assertEquals("john@example.com", savedUser.firstValue.email)
        assertEquals("password-hash", savedUser.firstValue.passwordHash)
    }

    @Test
    fun `login rejects unknown email`() {
        whenever(usersRepository.findByEmail("john@example.com")).thenReturn(null)

        assertThrows<IllegalArgumentException> {
            authService.login("john@example.com", "Strong1Pass")
        }
    }

    @Test
    fun `login rejects locked account`() {
        val user = user(lockedUntil = Instant.now().plusSeconds(60))
        whenever(usersRepository.findByEmail(user.email)).thenReturn(user)

        assertThrows<IllegalArgumentException> {
            authService.login(user.email, "Strong1Pass")
        }

        verifyNoInteractions(passwordEncoder)
    }

    @Test
    fun `login increments failed attempts`() {
        val user = user(failedLoginAttempts = 1)
        whenever(usersRepository.findByEmail(user.email)).thenReturn(user)
        whenever(passwordEncoder.matches("wrong", user.passwordHash)).thenReturn(false)

        assertThrows<IllegalArgumentException> {
            authService.login(user.email, "wrong")
        }

        assertEquals(2, user.failedLoginAttempts)
        verify(usersRepository).save(user)
    }

    @Test
    fun `login locks account after fifth failed attempt`() {
        val user = user(failedLoginAttempts = 4)
        whenever(usersRepository.findByEmail(user.email)).thenReturn(user)
        whenever(passwordEncoder.matches("wrong", user.passwordHash)).thenReturn(false)

        assertThrows<IllegalArgumentException> {
            authService.login(user.email, "wrong")
        }

        assertEquals(0, user.failedLoginAttempts)
        assert(user.lockedUntil?.isAfter(Instant.now()) == true)
        verify(usersRepository).save(user)
    }

    @Test
    fun `login resets failed attempts and returns tokens`() {
        val user = user(failedLoginAttempts = 3)
        whenever(usersRepository.findByEmail(user.email)).thenReturn(user)
        whenever(passwordEncoder.matches("Strong1Pass", user.passwordHash)).thenReturn(true)

        val result = authService.login(user.email, "Strong1Pass")

        assertEquals(0, user.failedLoginAttempts)
        assertEquals(null, user.lockedUntil)
        assertEquals("access-token", result.accessToken)
        verify(usersRepository).save(user)
    }

    @Test
    fun `refresh rejects access token`() {
        whenever(jwtService.parse("token")).thenReturn(
            ParsedToken(USER_ID.toString(), JwtTokenType.ACCESS, 0)
        )

        assertThrows<IllegalArgumentException> {
            authService.refresh("token")
        }
    }

    @Test
    fun `refresh rejects revoked token`() {
        val user = user(tokenVersion = 2)
        whenever(jwtService.parse("token")).thenReturn(
            ParsedToken(USER_ID.toString(), JwtTokenType.REFRESH, 1)
        )
        whenever(usersRepository.findById(USER_ID)).thenReturn(Optional.of(user))

        assertThrows<IllegalArgumentException> {
            authService.refresh("token")
        }
    }

    @Test
    fun `refresh returns new tokens`() {
        val user = user(tokenVersion = 2)
        whenever(jwtService.parse("token")).thenReturn(
            ParsedToken(USER_ID.toString(), JwtTokenType.REFRESH, 2)
        )
        whenever(usersRepository.findById(USER_ID)).thenReturn(Optional.of(user))

        val result = authService.refresh("token")

        assertEquals("access-token", result.accessToken)
        assertEquals("refresh-token", result.refreshToken)
    }

    @Test
    fun `logout increments token version`() {
        val user = user(tokenVersion = 4)
        whenever(usersRepository.findById(USER_ID)).thenReturn(Optional.of(user))

        assertDoesNotThrow { authService.logout(USER_ID) }

        assertEquals(5, user.tokenVersion)
        verify(usersRepository).save(user)
    }

    @Test
    fun `delete rejects invalid password`() {
        val user = user()
        whenever(usersRepository.findById(USER_ID)).thenReturn(Optional.of(user))
        whenever(passwordEncoder.matches("wrong", user.passwordHash)).thenReturn(false)

        assertThrows<IllegalArgumentException> {
            authService.delete(USER_ID, "wrong")
        }
    }

    @Test
    fun `delete removes user with valid password`() {
        val user = user()
        whenever(usersRepository.findById(USER_ID)).thenReturn(Optional.of(user))
        whenever(passwordEncoder.matches("Strong1Pass", user.passwordHash)).thenReturn(true)

        assertDoesNotThrow { authService.delete(USER_ID, "Strong1Pass") }

        verify(usersRepository).delete(user)
    }

    private fun user(
        failedLoginAttempts: Int = 0,
        lockedUntil: Instant? = null,
        tokenVersion: Long = 0
    ) = UserEntity(
        id = USER_ID,
        firstName = "John",
        lastName = "Doe",
        email = "john@example.com",
        passwordHash = "password-hash",
        failedLoginAttempts = failedLoginAttempts,
        lockedUntil = lockedUntil,
        tokenVersion = tokenVersion
    )

    private companion object {

        val USER_ID: UUID = UUID.fromString("8f6d1d7d-4ef5-4c9d-b2ba-4d9c3ef6b7e3")
    }
}
