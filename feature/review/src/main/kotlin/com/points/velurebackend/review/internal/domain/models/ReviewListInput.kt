package com.points.velurebackend.review.internal.domain.models

import com.points.velurebackend.core.pagination.OffsetPagination
import java.util.UUID

internal data class ReviewListInput(
    val videoId: UUID,
    val pagination: OffsetPagination,
    val sort: ReviewSortOrder = ReviewSortOrder.NEWEST,
)

internal enum class ReviewSortOrder {
    NEWEST,
    OLDEST,
    LOWEST_RATING,
    HIGHEST_RATING,
}
