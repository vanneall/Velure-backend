package com.points.velurebackend.user.internal.data

import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import com.points.velurebackend.user.internal.domain.models.UserProfileRecord
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
internal class UserProfileDatasource(
    private val users: UserRepository,
) {

    @Transactional(readOnly = true)
    fun getProfile(userId: UUID): UserProfileRecord? =
        users.findById(userId).orElse(null)?.toProfileRecord()

    fun isEmailTakenByAnotherUser(input: UpdateUserProfileInput): Boolean {
        val ownerId = users.findIdByEmail(input.email)
        return ownerId != null && ownerId != input.userId
    }

    @Transactional
    fun updateProfile(input: UpdateUserProfileInput): UserProfileUpdateResult {
        val user = users.findById(input.userId).orElse(null)
            ?: return UserProfileUpdateResult.UserNotFound

        if (isEmailTakenByAnotherUser(input)) {
            return UserProfileUpdateResult.EmailAlreadyExists
        }

        user.firstName = input.firstName
        user.lastName = input.lastName
        user.email = input.email
        user.updatedAt = Instant.now()

        return UserProfileUpdateResult.Updated(user.toProfileRecord())
    }

    @Transactional
    fun updateImageUrl(userId: UUID, imageKind: ProfileImageKind, url: String?): UserProfileImageUpdateResult? {
        val user = users.findById(userId).orElse(null) ?: return null
        val previousObjectKey = user.objectKey(imageKind)
        user.setImage(imageKind, url = url, objectKey = null)
        user.updatedAt = Instant.now()
        return UserProfileImageUpdateResult(user.toProfileRecord(), previousObjectKey)
    }

    @Transactional
    fun updateImageObjectKey(
        userId: UUID,
        imageKind: ProfileImageKind,
        objectKey: String
    ): UserProfileImageUpdateResult? {
        val user = users.findById(userId).orElse(null) ?: return null
        val previousObjectKey = user.objectKey(imageKind)
        user.setImage(imageKind, url = null, objectKey = objectKey)
        user.updatedAt = Instant.now()
        return UserProfileImageUpdateResult(user.toProfileRecord(), previousObjectKey)
    }
}

private fun UserEntity.toProfileRecord() = UserProfileRecord(
    id = requireNotNull(id),
    firstName = firstName,
    lastName = lastName,
    email = email,
    avatarUrl = avatarUrl,
    avatarObjectKey = avatarObjectKey,
    wallpaperUrl = wallpaperUrl,
    wallpaperObjectKey = wallpaperObjectKey,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun UserEntity.objectKey(imageKind: ProfileImageKind): String? = when (imageKind) {
    ProfileImageKind.AVATAR -> avatarObjectKey
    ProfileImageKind.WALLPAPER -> wallpaperObjectKey
}

private fun UserEntity.setImage(imageKind: ProfileImageKind, url: String?, objectKey: String?) {
    when (imageKind) {
        ProfileImageKind.AVATAR -> {
            avatarUrl = url
            avatarObjectKey = objectKey
        }
        ProfileImageKind.WALLPAPER -> {
            wallpaperUrl = url
            wallpaperObjectKey = objectKey
        }
    }
}
