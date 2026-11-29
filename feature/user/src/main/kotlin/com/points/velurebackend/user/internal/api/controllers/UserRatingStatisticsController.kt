package com.points.velurebackend.user.internal.api.controllers

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.core.logging.handle
import com.points.velurebackend.core.logging.runBlockingWithLoggingContext
import com.points.velurebackend.user.internal.api.extensions.toResponse
import com.points.velurebackend.user.internal.api.extensions.toUserRatingsInput
import com.points.velurebackend.user.internal.api.generated.UserRatingStatisticsApi
import com.points.velurebackend.user.internal.api.generated.model.UserProfileReviewsQuery
import com.points.velurebackend.user.internal.api.generated.model.UserRatingSummaryResponse
import com.points.velurebackend.user.internal.api.generated.model.UserRatingsResponse
import com.points.velurebackend.user.internal.domain.services.UserRatingStatisticsService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController

@RestController
internal class UserRatingStatisticsController(
    private val statistics: UserRatingStatisticsService,
    private val currentUser: CurrentUserProvider,
) : UserRatingStatisticsApi {

    override fun getApiV1ProfileRatingStatistics(): ResponseEntity<UserRatingSummaryResponse> =
        runBlockingWithLoggingContext(
            values = mapOf("user_id" to currentUser.idOrNull()),
        ) {
            handle(
                map = { currentUser.requireId() },
                process = { userId -> statistics.getSummary(userId = userId) },
                respond = { summary -> ResponseEntity.ok(summary.toResponse()) },
            )
        }

    override fun getApiV1ProfileRatings(
        userProfileReviewsQuery: UserProfileReviewsQuery,
    ): ResponseEntity<UserRatingsResponse> = runBlockingWithLoggingContext(
        values = mapOf("user_id" to currentUser.idOrNull()),
    ) {
        handle(
            map = { userProfileReviewsQuery.toUserRatingsInput(userId = currentUser.requireId()) },
            process = { input -> statistics.getRatings(input = input) },
            respond = { ratings ->
                ResponseEntity.ok(
                    UserRatingsResponse(
                        items = ratings.items.map { rating -> rating.toResponse() },
                    )
                )
            },
        )
    }
}
