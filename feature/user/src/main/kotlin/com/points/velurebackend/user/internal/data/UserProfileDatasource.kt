package com.points.velurebackend.user.internal.data

import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.UserProfile
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.net.URI
import java.time.Instant
import java.util.UUID

@Service
internal class UserProfileDatasource(
    private val users: UserRepository,
) {

    @Transactional(readOnly = true)
    fun getProfile(userId: UUID): UserProfile? =
        users.findById(userId).orElse(null)?.toProfile()

    @Transactional
    fun updateProfile(input: UpdateUserProfileInput): UserProfileUpdateResult {
        val user = users.findById(input.userId).orElse(null)
            ?: return UserProfileUpdateResult.UserNotFound

        val emailOwnerId = users.findIdByEmail(input.email)
        if (emailOwnerId != null && emailOwnerId != input.userId) {
            return UserProfileUpdateResult.EmailAlreadyExists
        }

        user.firstName = input.firstName
        user.lastName = input.lastName
        user.email = input.email
        user.avatarUrl = input.avatarUrl
        user.updatedAt = Instant.now()

        return UserProfileUpdateResult.Updated(user.toProfile())
    }
}

private fun UserEntity.toProfile() = UserProfile(
    id = requireNotNull(id),
    firstName = firstName,
    lastName = lastName,
    email = email,
    avatarUrl = avatarUrl?.let(URI::create),
    createdAt = createdAt,
    updatedAt = updatedAt,
)
