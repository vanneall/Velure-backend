package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.auth.internal.domain.jwt.configuration.PasswordProperties
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.domain.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenData
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenType
import com.points.velurebackend.auth.internal.domain.jwt.service.TokenPair
import com.points.velurebackend.core.logging.Loggable
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.*

@Service
internal class AuthService(
    private val usersRepository: UserRepository,
    private val encoder: PasswordEncoder,
    private val jwtService: JwtService,
    private val passwordProperties: PasswordProperties
) {

    companion object : Loggable()

    @Transactional
    fun register(
        firstName: String?,
        lastName: String?,
        email: String?,
        password: String?
    ): TokenPair {
        val normalizedFirstName = firstName?.trim()
            ?: throw AuthException(AuthErrorCode.INVALID_REQUEST, "First name is required")
        val normalizedLastName = lastName?.trim()
            ?: throw AuthException(AuthErrorCode.INVALID_REQUEST, "Last name is required")
        val normalizedEmail = email?.trim()?.lowercase()
            ?: throw AuthException(AuthErrorCode.INVALID_REQUEST, "Email is required")
        val normalizedPassword = password
            ?: throw AuthException(AuthErrorCode.INVALID_REQUEST, "Password is required")

        if (normalizedFirstName.isEmpty()) {
            throw AuthException(AuthErrorCode.INVALID_REQUEST, "First name must not be blank")
        }
        if (normalizedLastName.isEmpty()) {
            throw AuthException(AuthErrorCode.INVALID_REQUEST, "Last name must not be blank")
        }
        if (usersRepository.existsByEmail(normalizedEmail)) {
            throw AuthException(AuthErrorCode.EMAIL_ALREADY_EXISTS, "Email is already registered")
        }
        validatePassword(normalizedPassword)

        val user = usersRepository.save(
            UserEntity(
                firstName = normalizedFirstName,
                lastName = normalizedLastName,
                email = normalizedEmail,
                passwordHash = requireNotNull(encoder.encode(normalizedPassword))
            )
        )

        logger.info { "User registered: user_id=${user.id}" }

        return issueTokens(user)
    }

    @Transactional(noRollbackFor = [IllegalArgumentException::class])
    fun login(email: String, password: String): TokenPair {
        val user = usersRepository.findByEmail(email.trim().lowercase())
            ?: run {
                throw AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Invalid credentials")
            }

        if (user.lockedUntil?.isAfter(Instant.now()) == true) {
            throw AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Account is temporarily locked")
        }

        if (!encoder.matches(password, user.passwordHash)) {
            user.failedLoginAttempts++

            if (user.failedLoginAttempts >= 5) {
                user.lockedUntil = Instant.now().plus(Duration.ofMinutes(15))
                user.failedLoginAttempts = 0
            }

            usersRepository.save(user)
            throw AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Invalid credentials")
        }

        user.failedLoginAttempts = 0
        user.lockedUntil = null
        usersRepository.save(user)

        logger.info { "User logged in: user_id=${user.id}" }

        return issueTokens(user)
    }

    @Transactional
    fun refresh(token: String): TokenPair {
        val parsedToken = jwtService.parse(token)

        if (parsedToken.type != JwtTokenType.REFRESH) {
            throw AuthException(AuthErrorCode.TOKEN_INVALID, "Invalid refresh token")
        }

        val user = findUser(parsedToken.userId)

        if (user.tokenVersion != parsedToken.version) {
            throw AuthException(AuthErrorCode.TOKEN_REVOKED, "Token has been revoked")
        }

        logger.info { "Token refreshed: user_id=${user.id}" }

        return issueTokens(user)
    }

    @Transactional
    fun logout(userId: UUID) {
        val user = findUser(userId.toString())
        user.tokenVersion++
        usersRepository.save(user)
        logger.info { "User logged out: user_id=$userId" }
    }

    @Transactional
    fun delete(userId: UUID, password: String) {
        val user = findUser(userId.toString())

        if (!encoder.matches(password, user.passwordHash)) {
            throw AuthException(AuthErrorCode.INVALID_CREDENTIALS, "Invalid credentials")
        }

        usersRepository.delete(user)
        logger.info { "User account deleted: user_id=$userId" }
    }

    private fun findUser(userId: String): UserEntity = usersRepository
        .findById(UUID.fromString(userId))
        .orElseThrow {
            AuthException(AuthErrorCode.USER_NOT_FOUND, "User was not found")
        }

    private fun validatePassword(password: String) {
        if (password.length < passwordProperties.minLength) {
            throw AuthException(
                AuthErrorCode.INVALID_PASSWORD,
                "Password must contain at least ${passwordProperties.minLength} characters"
            )
        }
        if (!password.any(Char::isUpperCase)) {
            throw AuthException(AuthErrorCode.INVALID_PASSWORD, "Password must contain an uppercase letter")
        }
        if (!password.any(Char::isDigit)) {
            throw AuthException(AuthErrorCode.INVALID_PASSWORD, "Password must contain a digit")
        }
    }

    private fun issueTokens(user: UserEntity) = TokenPair(
        accessToken = jwtService.access(user.toJwtTokenData()),
        refreshToken = jwtService.refresh(user.toJwtTokenData())
    )

    private fun UserEntity.toJwtTokenData() = JwtTokenData(
        userId = requireNotNull(id),
        tokenVersion = tokenVersion
    )
}
