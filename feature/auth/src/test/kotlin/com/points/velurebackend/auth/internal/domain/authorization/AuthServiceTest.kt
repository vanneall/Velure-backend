package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.AuthTestHelper.authUser
import com.points.velurebackend.auth.internal.AuthTestHelper.userId
import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.AuthTestHelper.authValidator
import com.points.velurebackend.auth.internal.assertAuthError
import com.points.velurebackend.auth.internal.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.errors.AuthValidationException
import com.points.velurebackend.auth.internal.errors.EmailAlreadyExistsException
import com.points.velurebackend.auth.internal.errors.InvalidCredentialsException
import com.points.velurebackend.auth.internal.errors.InvalidRefreshTokenException
import com.points.velurebackend.auth.internal.errors.InvalidSessionException
import io.jsonwebtoken.JwtException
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
import kotlin.test.assertSame

class AuthServiceTest {

    private val userDatasource = mockk<UserDatasource>()
    private val passwordEncoder = mockk<org.springframework.security.crypto.password.PasswordEncoder>()
    private val jwtService = mockk<JwtService>()
    private val authService = AuthService(
        userDatasource = userDatasource,
        encoder = passwordEncoder,
        jwtService = jwtService,
        validator = authValidator(),
    )

    init {
        every { userDatasource.existsByEmail(any()) } returns false
        every { passwordEncoder.encode(any()) } returns "password-hash"
        every { jwtService.access(any()) } returns "access-token"
        every { jwtService.refresh(any()) } returns "refresh-token"
    }

    @Test
    fun `register rejects blank first name`() {
        assertAuthError<AuthValidationException>(AuthErrorCode.INVALID_FIRST_NAME) {
            register("   ", "Doe", "john@example.com", "Strong1Pass")
        }

        verify(exactly = 0) { userDatasource.existsByEmail(any()) }
    }

    @Test
    fun `register rejects blank last name`() {
        assertAuthError<AuthValidationException>(AuthErrorCode.INVALID_LAST_NAME) {
            register("John", "   ", "john@example.com", "Strong1Pass")
        }

        verify(exactly = 0) { userDatasource.existsByEmail(any()) }
    }

    @Test
    fun `register rejects already registered email`() {
        every { userDatasource.existsByEmail("john@example.com") } returns true

        assertAuthError<EmailAlreadyExistsException>(AuthErrorCode.EMAIL_ALREADY_EXISTS) {
            register("John", "Doe", "JOHN@example.com", "Strong1Pass")
        }
    }

    @Test
    fun `register rejects password shorter than configured minimum`() {
        assertAuthError<AuthValidationException>(AuthErrorCode.PASSWORD_TOO_SHORT, "Password must contain at least 8 characters") {
            register("John", "Doe", "john@example.com", "Short1")
        }
    }

    @Test
    fun `register rejects password without uppercase letter`() {
        assertAuthError<AuthValidationException>(AuthErrorCode.PASSWORD_UPPERCASE_REQUIRED) {
            register("John", "Doe", "john@example.com", "lowercase1")
        }
    }

    @Test
    fun `register rejects password without digit`() {
        assertAuthError<AuthValidationException>(AuthErrorCode.PASSWORD_DIGIT_REQUIRED) {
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

        assertAuthError<InvalidCredentialsException>(AuthErrorCode.INVALID_CREDENTIALS) {
            login("john@example.com", "Strong1Pass")
        }
    }

    @Test
    fun `login rejects locked account`() {
        val authenticatedUser = authUser(lockedUntil = Instant.now().plusSeconds(60))
        every { userDatasource.findByEmail("john@example.com") } returns authenticatedUser

        assertAuthError<InvalidCredentialsException>(AuthErrorCode.INVALID_CREDENTIALS) {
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

        assertAuthError<InvalidCredentialsException>(AuthErrorCode.INVALID_CREDENTIALS) {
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

        assertAuthError<InvalidRefreshTokenException>(AuthErrorCode.TOKEN_INVALID) {
            authService.refresh("token")
        }
    }

    @Test
    fun `refresh rejects revoked token`() {
        val authenticatedUser = authUser(tokenVersion = 2)
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.REFRESH, 1)
        every { userDatasource.findTokenVersionById(userId) } returns authenticatedUser.tokenVersion

        assertAuthError<InvalidRefreshTokenException>(AuthErrorCode.TOKEN_INVALID) {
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

        assertAuthError<InvalidRefreshTokenException>(AuthErrorCode.TOKEN_INVALID) {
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

        assertAuthError<InvalidCredentialsException>(AuthErrorCode.INVALID_CREDENTIALS) {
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

    @Test
    fun `registration rejects all failed rules before database or password encoding`() {
        val error = assertAuthError<AuthValidationException>(AuthErrorCode.VALIDATION_FAILED) {
            authService.register(RegistrationInput(" ", " ", "invalid", "weak", "different"))
        }

        assertEquals(7, error.fieldErrors.size)
        verify(exactly = 0) { userDatasource.existsByEmail(any()) }
        verify(exactly = 0) { passwordEncoder.encode(any()) }
        verify(exactly = 0) { userDatasource.createUser(any(), any()) }
    }

    @Test
    fun `registration propagates a concurrent email conflict without issuing tokens`() {
        val conflict = EmailAlreadyExistsException()
        every { userDatasource.createUser(any(), any()) } throws conflict

        val error = assertAuthError<EmailAlreadyExistsException>(AuthErrorCode.EMAIL_ALREADY_EXISTS) {
            register("John", "Doe", "john@example.com", "Strong1Pass")
        }

        assertSame(conflict, error)
        verify(exactly = 0) { jwtService.access(any()) }
    }

    @Test
    fun `refresh reports an invalid user id as a token error`() {
        every { jwtService.parse("token") } returns ParsedToken("invalid", JwtTokenType.REFRESH, 1)

        assertAuthError<InvalidRefreshTokenException>(AuthErrorCode.TOKEN_INVALID) {
            authService.refresh("token")
        }
        verify(exactly = 0) { userDatasource.findTokenVersionById(any()) }
    }

    @Test
    fun `refresh protects parser details and preserves the cause`() {
        val failure = JwtException("private parser details")
        every { jwtService.parse("bad") } throws failure

        val error = assertAuthError<InvalidRefreshTokenException>(AuthErrorCode.TOKEN_INVALID) {
            authService.refresh("bad")
        }
        assertSame(failure, error.cause)
    }

    @Test
    fun `refresh rejects blank token`() {
        every { jwtService.parse(" ") } throws IllegalArgumentException()

        assertAuthError<InvalidRefreshTokenException>(AuthErrorCode.TOKEN_INVALID) { authService.refresh(" ") }
    }

    @Test
    fun `refresh does not misclassify storage failures as invalid tokens`() {
        every { jwtService.parse("token") } returns ParsedToken(userId.toString(), JwtTokenType.REFRESH, 1)
        val failure = IllegalArgumentException("storage failure")
        every { userDatasource.findTokenVersionById(userId) } throws failure

        assertSame(failure, assertFailsWith<IllegalArgumentException> { authService.refresh("token") })
    }

    @Test
    fun `logout rejects missing user`() {
        every { userDatasource.incrementTokenVersion(userId) } returns false

        assertAuthError<InvalidSessionException>(AuthErrorCode.UNAUTHORIZED) { authService.logout(userId) }
    }

    @Test
    fun `delete rejects missing user before password verification`() {
        every { userDatasource.findPasswordHashById(userId) } returns null

        assertAuthError<InvalidSessionException>(AuthErrorCode.UNAUTHORIZED) { deleteAccount(userId, "password") }
        verify(exactly = 0) { userDatasource.deleteUserById(any()) }
    }

    @Test
    fun `delete rejects account removed during verification`() {
        every { userDatasource.findPasswordHashById(userId) } returns "hash"
        every { passwordEncoder.matches(any(), "hash") } returns true
        every { userDatasource.deleteUserById(userId) } returns false

        assertAuthError<InvalidSessionException>(AuthErrorCode.UNAUTHORIZED) { deleteAccount(userId, "password") }
    }

    private fun register(firstName: String, lastName: String, email: String, password: String) =
        authService.register(
            RegistrationInput(
                firstName = firstName,
                lastName = lastName,
                email = email,
                password = password,
                passwordConfirmation = password,
            )
        )

    private fun login(email: String, password: String) =
        authService.login(LoginInput(email = email, password = password))

    private fun deleteAccount(userId: java.util.UUID, password: String) =
        authService.delete(DeleteAccountInput(userId = userId, password = password))
}
