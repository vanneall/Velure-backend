package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.user.internal.domain.errors.UserErrorCode
import com.points.velurebackend.user.internal.domain.errors.UserException
import com.points.velurebackend.user.internal.domain.models.UserProfile
import com.points.velurebackend.core.logging.Loggable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.net.URI
import java.time.Instant
import java.util.UUID

@Service
internal class UserProfileService(
    private val users: UserRepository
) : Loggable() {

    @Transactional(readOnly = true)
    fun get(userId: UUID): UserProfile {
        logger.debug { "User profile loaded: user_id=$userId" }
        return findUser(userId).toProfile()
    }

    @Transactional
    fun update(
        userId: UUID,
        firstName: String,
        lastName: String,
        email: String,
        avatarUrl: String?
    ): UserProfile {
        val user = findUser(userId)
        val normalizedFirstName = normalizeName(firstName, "First name")
        val normalizedLastName = normalizeName(lastName, "Last name")
        val normalizedEmail = normalizeEmail(email)
        val normalizedAvatarUrl = normalizeAvatarUrl(avatarUrl)
        val userWithEmail = users.findByEmail(normalizedEmail)

        if (userWithEmail != null && userWithEmail.id != userId) {
            throw UserException(
                UserErrorCode.EMAIL_ALREADY_EXISTS,
                "Email is already used by another account"
            )
        }

        user.firstName = normalizedFirstName
        user.lastName = normalizedLastName
        user.email = normalizedEmail
        user.avatarUrl = normalizedAvatarUrl?.toASCIIString()
        user.updatedAt = Instant.now()

        val profile = users.save(user).toProfile()
        logger.info { "User profile updated: user_id=$userId" }
        return profile
    }

    private fun findUser(userId: UUID): UserEntity = users.findById(userId).orElseThrow {
        UserException(UserErrorCode.USER_NOT_FOUND, "User was not found")
    }

    private fun normalizeName(value: String, fieldName: String): String {
        val normalized = value.trim()
        if (normalized.isEmpty() || normalized.length > MAX_NAME_LENGTH) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "$fieldName is invalid")
        }
        return normalized
    }

    private fun normalizeEmail(value: String): String {
        val normalized = value.trim().lowercase()
        if (normalized.length > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matches(normalized)) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Email is invalid")
        }
        return normalized
    }

    private fun normalizeAvatarUrl(value: String?): URI? {
        val normalized = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        if (normalized.length > MAX_AVATAR_URL_LENGTH) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Avatar URL is too long")
        }

        val uri = runCatching { URI.create(normalized) }.getOrElse {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Avatar URL is invalid")
        }
        if (uri.scheme !in ALLOWED_AVATAR_SCHEMES || uri.host.isNullOrBlank()) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Avatar URL must use HTTP or HTTPS")
        }
        return uri
    }

    private fun UserEntity.toProfile() = UserProfile(
        id = requireNotNull(id),
        firstName = firstName,
        lastName = lastName,
        email = email,
        avatarUrl = avatarUrl?.let(URI::create),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private companion object {
        const val MAX_NAME_LENGTH = 255
        const val MAX_EMAIL_LENGTH = 320
        const val MAX_AVATAR_URL_LENGTH = 2_048
        val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        val ALLOWED_AVATAR_SCHEMES = setOf("http", "https")
    }
}
