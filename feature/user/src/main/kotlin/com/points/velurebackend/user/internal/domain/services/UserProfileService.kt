package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserReviewDetails
import com.points.velurebackend.user.internal.data.ProfileImageStorage
import com.points.velurebackend.user.internal.data.UserProfileDatasource
import com.points.velurebackend.user.internal.data.UserProfileUpdateResult
import com.points.velurebackend.user.internal.domain.errors.UserErrorCode
import com.points.velurebackend.user.internal.domain.errors.UserException
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.UpdateProfileImageUrlInput
import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import com.points.velurebackend.user.internal.domain.models.UploadProfileImageInput
import com.points.velurebackend.user.internal.domain.models.UserProfileReviewsInput
import com.points.velurebackend.user.internal.domain.models.UserProfile
import com.points.velurebackend.user.internal.domain.models.UserProfileRecord
import org.springframework.stereotype.Service
import java.net.URI
import java.util.UUID

@Service
internal class UserProfileService(
    private val datasource: UserProfileDatasource,
    private val imageStorage: ProfileImageStorage,
    private val reviews: ReviewRegistry,
) {

    fun get(userId: UUID): UserProfile = (datasource.getProfile(userId)
        ?: throw userNotFound()).also {
        logger.debug { "User profile loaded: user_id=$userId" }
    }.toUserProfile()

    fun update(input: UpdateUserProfileInput): UserProfile {
        val normalizedInput = normalizeAndValidate(input)

        return when (val result = datasource.updateProfile(input = normalizedInput)) {
            is UserProfileUpdateResult.Updated -> result.profile.toUserProfile().also {
                logger.info { "User profile updated: user_id=${input.userId}" }
            }
            UserProfileUpdateResult.UserNotFound -> throw userNotFound()
            UserProfileUpdateResult.EmailAlreadyExists -> throw UserException(
                UserErrorCode.EMAIL_ALREADY_EXISTS,
                "Email is already used by another account",
            )
        }
    }

    fun updateImageUrl(input: UpdateProfileImageUrlInput): UserProfile {
        val normalizedUrl = normalizeImageUrl(input.url)
        val result = datasource.updateImageUrl(input.userId, input.imageKind, normalizedUrl) ?: throw userNotFound()
        deleteReplacedImage(result.previousObjectKey)
        logger.info { "User profile image URL updated: user_id=${input.userId}, image_type=${input.imageKind.name.lowercase()}" }
        return result.profile.toUserProfile()
    }

    fun removeImage(userId: UUID, imageKind: ProfileImageKind): UserProfile {
        val result = datasource.updateImageUrl(userId, imageKind, null) ?: throw userNotFound()
        deleteReplacedImage(result.previousObjectKey)
        logger.info { "User profile image removed: user_id=$userId, image_type=${imageKind.name.lowercase()}" }
        return result.profile.toUserProfile()
    }

    fun uploadImage(input: UploadProfileImageInput): UserProfile {
        val normalizedContentType = input.contentType?.substringBefore(';')?.trim()?.lowercase()
        if (normalizedContentType !in SUPPORTED_IMAGE_TYPES) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Image must be a JPEG, PNG, or WebP file")
        }
        if (input.bytes.isEmpty() || input.bytes.size > MAX_IMAGE_SIZE_BYTES) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Image must be non-empty and no larger than 10 MB")
        }
        if (detectImageType(input.bytes) != normalizedContentType) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Image content does not match its file type")
        }

        val objectKey = imageStorage.upload(
            userId = input.userId,
            imageKind = input.imageKind,
            contentType = requireNotNull(normalizedContentType),
            bytes = input.bytes,
        )
        val result = try {
            datasource.updateImageObjectKey(input.userId, input.imageKind, objectKey)
        } catch (exception: Exception) {
            deleteReplacedImage(objectKey)
            throw exception
        }
        if (result == null) {
            deleteReplacedImage(objectKey)
            throw userNotFound()
        }

        deleteReplacedImage(result.previousObjectKey)
        logger.info { "User profile image uploaded: user_id=${input.userId}, image_type=${input.imageKind.name.lowercase()}, size_bytes=${input.bytes.size}" }
        return result.profile.toUserProfile()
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

    private fun normalizeImageUrl(value: String?): String? {
        val normalized = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        if (normalized.length > MAX_IMAGE_URL_LENGTH) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Image URL is too long")
        }

        val uri = runCatching { URI.create(normalized) }.getOrElse {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Image URL is invalid")
        }
        if (uri.scheme !in ALLOWED_IMAGE_SCHEMES || uri.host.isNullOrBlank()) {
            throw UserException(UserErrorCode.INVALID_PROFILE, "Image URL must use HTTP or HTTPS")
        }
        return uri.toASCIIString()
    }

    private fun userNotFound() = UserException(UserErrorCode.USER_NOT_FOUND, "User was not found")

    private fun detectImageType(bytes: ByteArray): String? = when {
        bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() -> "image/jpeg"
        bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(PNG_SIGNATURE) -> "image/png"
        bytes.size >= 12 && bytes.copyOfRange(0, 4).decodeToString() == "RIFF" &&
            bytes.copyOfRange(8, 12).decodeToString() == "WEBP" -> "image/webp"
        else -> null
    }

    private fun UserProfileRecord.toUserProfile() = UserProfile(
        id = id,
        firstName = firstName,
        lastName = lastName,
        email = email,
        avatarUrl = avatarUrl?.let(URI::create) ?: avatarObjectKey?.let(imageStorage::createUrl),
        wallpaperUrl = wallpaperUrl?.let(URI::create) ?: wallpaperObjectKey?.let(imageStorage::createUrl),
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun deleteReplacedImage(objectKey: String?) {
        if (objectKey == null) return
        runCatching { imageStorage.delete(objectKey) }
            .onFailure { exception -> logger.warn(exception) { "Replaced profile image could not be deleted from object storage" } }
    }

    private companion object : Loggable() {
        const val MAX_NAME_LENGTH = 255
        const val MAX_EMAIL_LENGTH = 320
        const val MAX_IMAGE_URL_LENGTH = 2_048
        const val MAX_IMAGE_SIZE_BYTES = 10 * 1024 * 1024
        val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val SUPPORTED_IMAGE_TYPES = setOf("image/jpeg", "image/png", "image/webp")
        val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        val ALLOWED_IMAGE_SCHEMES = setOf("http", "https")
    }
}
