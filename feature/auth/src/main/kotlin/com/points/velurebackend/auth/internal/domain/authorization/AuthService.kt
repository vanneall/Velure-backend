package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenData
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenType
import com.points.velurebackend.auth.internal.domain.jwt.service.TokenPair
import com.points.velurebackend.auth.internal.errors.EmailAlreadyExistsException
import com.points.velurebackend.auth.internal.errors.InvalidCredentialsException
import com.points.velurebackend.auth.internal.errors.InvalidRefreshTokenException
import com.points.velurebackend.auth.internal.errors.InvalidSessionException
import com.points.velurebackend.core.logging.Loggable
import io.jsonwebtoken.JwtException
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
    private val validator: AuthValidator,
) {

    fun register(input: RegistrationInput): TokenPair {
        val normalizedInput = input.copy(
            firstName = input.firstName.trim(),
            lastName = input.lastName.trim(),
            email = input.email.trim().lowercase(),
        )
        validator.validate(normalizedInput)
        if (userDatasource.existsByEmail(normalizedInput.email)) throw EmailAlreadyExistsException()

        val passwordHash = checkNotNull(encoder.encode(normalizedInput.password)) {
            "Password encoder returned no hash"
        }
        val userId = userDatasource.createUser(input = normalizedInput, passwordHash = passwordHash)

        logger.info { "User registered: user_id=$userId" }
        return issueTokens(userId = userId, tokenVersion = INITIAL_TOKEN_VERSION)
    }

    fun login(input: LoginInput): TokenPair {
        val user = userDatasource.findByEmail(email = input.email.trim().lowercase())
            ?: throw InvalidCredentialsException()

        if (user.lockedUntil?.isAfter(Instant.now()) == true) {
            throw InvalidCredentialsException()
        }

        if (!encoder.matches(input.password, user.passwordHash)) {
            userDatasource.recordFailedLoginAttempt(
                userId = user.id,
                maxAttempts = MAX_FAILED_LOGIN_ATTEMPTS,
                lockedUntil = Instant.now().plus(ACCOUNT_LOCK_DURATION),
            )
            throw InvalidCredentialsException()
        }

        userDatasource.resetLoginState(userId = user.id)
        logger.info { "User logged in: user_id=${user.id}" }
        return issueTokens(userId = user.id, tokenVersion = user.tokenVersion)
    }

    fun refresh(token: String): TokenPair {
        val parsedToken = try {
            jwtService.parse(token)
        } catch (exception: JwtException) {
            throw InvalidRefreshTokenException(exception)
        } catch (exception: IllegalArgumentException) {
            throw InvalidRefreshTokenException(exception)
        }
        if (parsedToken.type != JwtTokenType.REFRESH) throw InvalidRefreshTokenException()

        val userId = try {
            UUID.fromString(parsedToken.userId)
        } catch (exception: IllegalArgumentException) {
            throw InvalidRefreshTokenException(exception)
        }
        val tokenVersion = userDatasource.findTokenVersionById(id = userId)
        if (tokenVersion != parsedToken.version) throw InvalidRefreshTokenException()

        logger.info { "Token refreshed: user_id=$userId" }
        return issueTokens(userId = userId, tokenVersion = tokenVersion)
    }

    fun logout(userId: UUID) {
        if (!userDatasource.incrementTokenVersion(userId)) {
            throw InvalidSessionException()
        }
        logger.info { "User logged out: user_id=$userId" }
    }

    fun delete(input: DeleteAccountInput) {
        val passwordHash = userDatasource.findPasswordHashById(id = input.userId)
            ?: throw InvalidSessionException()
        if (!encoder.matches(input.password, passwordHash)) {
            throw InvalidCredentialsException()
        }

        if (!userDatasource.deleteUserById(input.userId)) {
            throw InvalidSessionException()
        }
        logger.info { "User account deleted: user_id=${input.userId}" }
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
