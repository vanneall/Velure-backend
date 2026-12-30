package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.api.review.UserReviewDetails
import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.user.internal.data.ProfileImageStorage
import com.points.velurebackend.user.internal.data.UserProfileDatasource
import com.points.velurebackend.user.internal.data.UserProfileUpdateResult
import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import com.points.velurebackend.user.internal.domain.models.UpdateProfileImageUrlInput
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.UploadProfileImageInput
import com.points.velurebackend.user.internal.domain.models.UserProfile
import com.points.velurebackend.user.internal.domain.models.UserProfileRecord
import com.points.velurebackend.user.internal.domain.models.UserProfileReviewsInput
import com.points.velurebackend.user.internal.errors.UserEmailAlreadyExistsException
import com.points.velurebackend.user.internal.errors.UserNotFoundException
import java.net.URI
import java.util.UUID
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service

@Service
internal class UserProfileService(
    private val datasource: UserProfileDatasource,
    private val imageStorage: ProfileImageStorage,
    private val reviews: ReviewRegistry,
    private val validator: UserValidator,
) {

    fun get(userId: UUID): UserProfile = (datasource.getProfile(userId)
        ?: throw UserNotFoundException()).also {
        logger.debug { "User profile loaded: user_id=$userId" }
    }.toUserProfile()

    fun update(input: UpdateUserProfileInput): UserProfile {
        val profile = validator.normalizeProfile(input)
        val result = try {
            datasource.updateProfile(profile)
        } catch (exception: DataIntegrityViolationException) {
            if (datasource.isEmailTakenByAnotherUser(profile)) throw UserEmailAlreadyExistsException(exception)
            throw exception
        }
        return when (result) {
            is UserProfileUpdateResult.Updated -> result.profile.toUserProfile().also {
                logger.info { "User profile updated: user_id=${input.userId}" }
            }
            UserProfileUpdateResult.UserNotFound -> throw UserNotFoundException()
            UserProfileUpdateResult.EmailAlreadyExists -> throw UserEmailAlreadyExistsException()
        }
    }

    fun updateImageUrl(input: UpdateProfileImageUrlInput): UserProfile {
        val normalizedUrl = validator.normalizeImageUrl(input.url)
        val result = datasource.updateImageUrl(input.userId, input.imageKind, normalizedUrl) ?: throw UserNotFoundException()
        deleteReplacedImage(result.previousObjectKey)
        logger.info { "User profile image URL updated: user_id=${input.userId}, image_type=${input.imageKind.name.lowercase()}" }
        return result.profile.toUserProfile()
    }

    fun removeImage(userId: UUID, imageKind: ProfileImageKind): UserProfile {
        val result = datasource.updateImageUrl(userId, imageKind, null) ?: throw UserNotFoundException()
        deleteReplacedImage(result.previousObjectKey)
        logger.info { "User profile image removed: user_id=$userId, image_type=${imageKind.name.lowercase()}" }
        return result.profile.toUserProfile()
    }

    fun uploadImage(input: UploadProfileImageInput): UserProfile {
        val normalizedContentType = validator.validateImage(input)
        val objectKey = imageStorage.upload(
            userId = input.userId,
            imageKind = input.imageKind,
            contentType = normalizedContentType,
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
            throw UserNotFoundException()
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

    private companion object : Loggable()
}
