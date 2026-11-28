package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.domain.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import com.points.velurebackend.auth.internal.domain.jwt.configuration.PasswordProperties
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenData
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenType
import com.points.velurebackend.auth.internal.domain.jwt.service.TokenPair
import com.points.velurebackend.core.logging.Loggable
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant
import java.util.UUID

@Service
internal class AuthService(
    private val userDatasource: UserDatasource,
    private val encoder: PasswordEncoder,
    private val jwtService: JwtService,
    private val passwordProperties: PasswordProperties,
) {

    fun register(input: RegistrationInput): TokenPair {
        val normalizedInput = normalizeAndValidateRegistration(input)
        val passwordHash = requireNotNull(encoder.encode(normalizedInput.password)) {
            "Password encoder returned no hash"
        }
        val userId = try {
            userDatasource.createUser(input = normalizedInput, passwordHash = passwordHash)
        } catch (exception: DataIntegrityViolationException) {
            if (!userDatasource.existsByEmail(normalizedInput.email)) throw exception
            throw emailAlreadyExists()
        }

        logger.info { "User registered: user_id=$userId" }
        return issueTokens(userId = userId, tokenVersion = INITIAL_TOKEN_VERSION)
    }

    fun login(input: LoginInput): TokenPair {
        val user = userDatasource.findByEmail(email = input.email.trim().lowercase())
            ?: throw AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Invalid credentials")

        if (user.lockedUntil?.isAfter(Instant.now()) == true) {
            throw AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Account is temporarily locked")
        }

        if (!encoder.matches(input.password, user.passwordHash)) {
            userDatasource.recordFailedLoginAttempt(
                userId = user.id,
                maxAttempts = MAX_FAILED_LOGIN_ATTEMPTS,
                lockedUntil = Instant.now().plus(ACCOUNT_LOCK_DURATION),
            )
            throw AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Invalid credentials")
        }

        userDatasource.resetLoginState(userId = user.id)
        logger.info { "User logged in: user_id=${user.id}" }
        return issueTokens(userId = user.id, tokenVersion = user.tokenVersion)
    }

    fun refresh(token: String): TokenPair {
        val parsedToken = jwtService.parse(token)
        if (parsedToken.type != JwtTokenType.REFRESH) {
            throw AuthException(AuthErrorCode.TOKEN_INVALID, "Invalid refresh token")
        }

        val userId = UUID.fromString(parsedToken.userId)
        val tokenVersion = userDatasource.findTokenVersionById(id = userId)
            ?: throw AuthException(AuthErrorCode.USER_NOT_FOUND, "User was not found")
        if (tokenVersion != parsedToken.version) {
            throw AuthException(AuthErrorCode.TOKEN_REVOKED, "Token has been revoked")
        }

        logger.info { "Token refreshed: user_id=$userId" }
        return issueTokens(userId = userId, tokenVersion = tokenVersion)
    }

    fun logout(userId: UUID) {
        if (!userDatasource.incrementTokenVersion(userId)) {
            throw AuthException(AuthErrorCode.USER_NOT_FOUND, "User was not found")
        }
        logger.info { "User logged out: user_id=$userId" }
    }

    fun delete(input: DeleteAccountInput) {
        val passwordHash = userDatasource.findPasswordHashById(id = input.userId)
            ?: throw AuthException(AuthErrorCode.USER_NOT_FOUND, "User was not found")
        if (!encoder.matches(input.password, passwordHash)) {
            throw AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Invalid credentials")
        }

        if (!userDatasource.deleteUserById(input.userId)) {
            throw AuthException(AuthErrorCode.USER_NOT_FOUND, "User was not found")
        }
        logger.info { "User account deleted: user_id=${input.userId}" }
    }

    private fun normalizeAndValidateRegistration(input: RegistrationInput): RegistrationInput {
        val normalizedInput = input.copy(
            firstName = input.firstName.trim(),
            lastName = input.lastName.trim(),
            email = input.email.trim().lowercase(),
        )

        if (normalizedInput.firstName.isEmpty()) {
            throw AuthException(AuthErrorCode.INVALID_REQUEST, "First name must not be blank")
        }
        if (normalizedInput.lastName.isEmpty()) {
            throw AuthException(AuthErrorCode.INVALID_REQUEST, "Last name must not be blank")
        }
        validatePassword(normalizedInput.password)
        if (userDatasource.existsByEmail(email = normalizedInput.email)) {
            throw emailAlreadyExists()
        }
        return normalizedInput
    }

    private fun emailAlreadyExists() =
        AuthException(AuthErrorCode.EMAIL_ALREADY_EXISTS, "Email is already registered")

    private fun validatePassword(password: String) {
        if (password.length < passwordProperties.minLength) {
            throw AuthException(
                AuthErrorCode.INVALID_PASSWORD,
                "Password must contain at least ${passwordProperties.minLength} characters",
            )
        }
        if (!password.any(Char::isUpperCase)) {
            throw AuthException(AuthErrorCode.INVALID_PASSWORD, "Password must contain an uppercase letter")
        }
        if (!password.any(Char::isDigit)) {
            throw AuthException(AuthErrorCode.INVALID_PASSWORD, "Password must contain a digit")
        }
    }

    private fun issueTokens(userId: UUID, tokenVersion: Long): TokenPair {
        val tokenData = JwtTokenData(userId = userId, tokenVersion = tokenVersion)
        return TokenPair(
            accessToken = jwtService.access(tokenData),
            refreshToken = jwtService.refresh(tokenData),
        )
    }

    private companion object : Loggable() {
        const val MAX_FAILED_LOGIN_ATTEMPTS = 5
        val ACCOUNT_LOCK_DURATION: Duration = Duration.ofMinutes(15)
        const val INITIAL_TOKEN_VERSION = 0L
    }
}
