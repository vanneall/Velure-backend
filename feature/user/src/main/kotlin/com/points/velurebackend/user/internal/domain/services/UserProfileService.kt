package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserReviewDetails
import com.points.velurebackend.user.internal.data.UserProfileDatasource
import com.points.velurebackend.user.internal.data.UserProfileUpdateResult
import com.points.velurebackend.user.internal.domain.errors.UserErrorCode
import com.points.velurebackend.user.internal.domain.errors.UserException
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.UserProfileReviewsInput
import com.points.velurebackend.user.internal.domain.models.UserProfile
import org.springframework.stereotype.Service
import java.net.URI
import java.util.UUID

@Service
internal class UserProfileService(
    private val datasource: UserProfileDatasource,
    private val reviews: ReviewRegistry,
) {

    fun get(userId: UUID): UserProfile = (datasource.getProfile(userId)
        ?: throw userNotFound()).also {
        logger.debug { "User profile loaded: user_id=$userId" }
    }

    fun update(input: UpdateUserProfileInput): UserProfile {
        val normalizedInput = normalizeAndValidate(input)

        return when (val result = datasource.updateProfile(input = normalizedInput)) {
            is UserProfileUpdateResult.Updated -> result.profile.also {
                logger.info { "User profile updated: user_id=${input.userId}" }
            }
            UserProfileUpdateResult.UserNotFound -> throw userNotFound()
            UserProfileUpdateResult.EmailAlreadyExists -> throw UserException(
                UserErrorCode.EMAIL_ALREADY_EXISTS,
                "Email is already used by another account",
            )
        }
    }

    fun getReviews(input: UserProfileReviewsInput): List<UserReviewDetails> =
        reviews.getUserReviewDetails(
            userId = input.userId,
            page = input.page,
            size = input.size,
        )

    private fun normalizeAndValidate(input: UpdateUserProfileInput): UpdateUserProfileInput {
        val normalizedInput = input.copy(
            firstName = input.firstName.trim(),
            lastName = input.lastName.trim(),
            email = input.email.trim().lowercase(),
            avatarUrl = normalizeAvatarUrl(input.avatarUrl),
        )

        if (normalizedInput.firstName.isEmpty() || normalizedInput.firstName.length > MAX_NAME_LENGTH) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "First name is invalid")
        }
        if (normalizedInput.lastName.isEmpty() || normalizedInput.lastName.length > MAX_NAME_LENGTH) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Last name is invalid")
        }
        if (normalizedInput.email.length > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matches(normalizedInput.email)) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Email is invalid")
        }

        return normalizedInput
    }

    private fun normalizeAvatarUrl(value: String?): String? {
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
        return uri.toASCIIString()
    }

    private fun userNotFound() = UserException(UserErrorCode.USER_NOT_FOUND, "User was not found")

    private companion object : Loggable() {
        const val MAX_NAME_LENGTH = 255
        const val MAX_EMAIL_LENGTH = 320
        const val MAX_AVATAR_URL_LENGTH = 2_048
        val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        val ALLOWED_AVATAR_SCHEMES = setOf("http", "https")
    }
}
