package com.points.velurebackend.user.internal.api.controllers

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.user.internal.api.generated.UserProfileApi
import com.points.velurebackend.user.internal.api.generated.model.UpdateUserProfileRequest
import com.points.velurebackend.user.internal.api.generated.model.UserProfileResponse
import com.points.velurebackend.user.internal.domain.models.UserProfile
import com.points.velurebackend.user.internal.domain.services.UserProfileService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
internal class UserProfileController(
    private val profiles: UserProfileService,
    private val currentUser: CurrentUserProvider,
) : UserProfileApi {

    override fun getApiV1Profile(): ResponseEntity<UserProfileResponse> =
        ResponseEntity.ok(profiles.get(currentUser.requireId()).toResponse())

    override fun putApiV1Profile(
        updateUserProfileRequest: UpdateUserProfileRequest
    ): ResponseEntity<UserProfileResponse> = ResponseEntity.ok(
        profiles.update(
            userId = currentUser.requireId(),
            firstName = updateUserProfileRequest.firstName,
            lastName = updateUserProfileRequest.lastName,
            email = updateUserProfileRequest.email,
            avatarUrl = updateUserProfileRequest.avatarUrl?.toString()
        ).toResponse()
    )

    private fun UserProfile.toResponse() = UserProfileResponse(
        id = id,
        firstName = firstName,
        lastName = lastName,
        email = email,
        avatarUrl = avatarUrl,
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
        updatedAt = updatedAt.atOffset(ZoneOffset.UTC)
    )
}
