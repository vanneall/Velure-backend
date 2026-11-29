package com.points.velurebackend.user.internal.api.controllers

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.logging.handle
import com.points.velurebackend.core.logging.runBlockingWithLoggingContext
import com.points.velurebackend.user.internal.api.extensions.toInput
import com.points.velurebackend.user.internal.api.extensions.toResponse
import com.points.velurebackend.user.internal.api.extensions.toResponse as reviewToResponse
import com.points.velurebackend.user.internal.api.generated.UserProfileApi
import com.points.velurebackend.user.internal.api.generated.model.UpdateUserProfileRequest
import com.points.velurebackend.user.internal.api.generated.model.UserProfileResponse
import com.points.velurebackend.user.internal.api.generated.model.UserProfileReviewsQuery
import com.points.velurebackend.user.internal.api.generated.model.UserProfileReviewsResponse
import com.points.velurebackend.user.internal.domain.services.UserProfileService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController

@RestController
internal class UserProfileController(
    private val profiles: UserProfileService,
    private val currentUser: CurrentUserProvider,
) : UserProfileApi {

    override fun getApiV1Profile(): ResponseEntity<UserProfileResponse> = runBlockingWithLoggingContext(
        values = mapOf("user_id" to currentUser.idOrNull()),
    ) {
        handle(
            map = { currentUser.requireId() },
            process = { userId -> profiles.get(userId = userId) },
            respond = { profile -> ResponseEntity.ok(profile.toResponse()) },
        )
    }

    override fun getApiV1ProfileReviews(
        userProfileReviewsQuery: UserProfileReviewsQuery,
    ): ResponseEntity<UserProfileReviewsResponse> = runBlockingWithLoggingContext(
        values = mapOf("user_id" to currentUser.idOrNull()),
    ) {
        handle(
            map = { userProfileReviewsQuery.toInput(userId = currentUser.requireId()) },
            process = { input -> profiles.getReviews(input = input) },
            respond = { reviews ->
                ResponseEntity.ok(
                    UserProfileReviewsResponse(
                        items = reviews.map { review -> review.reviewToResponse() },
                    )
                )
            },
        )
    }

    override fun putApiV1Profile(
        updateUserProfileRequest: UpdateUserProfileRequest,
    ): ResponseEntity<UserProfileResponse> = runBlockingWithLoggingContext(
        values = mapOf("user_id" to currentUser.idOrNull()),
    ) {
        handle(
            map = { updateUserProfileRequest.toInput(userId = currentUser.requireId()) },
            process = { input -> profiles.update(input = input) },
            respond = { profile -> ResponseEntity.ok(profile.toResponse()) },
        )
    }
}
