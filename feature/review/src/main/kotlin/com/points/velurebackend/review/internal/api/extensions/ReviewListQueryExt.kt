package com.points.velurebackend.review.internal.api.extensions

import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.review.internal.api.generated.model.ReviewListQuery
import com.points.velurebackend.review.internal.domain.models.ReviewListInput
import com.points.velurebackend.review.internal.domain.models.ReviewSortOrder
import java.util.UUID

internal fun ReviewListQuery.toInput(videoId: UUID) = ReviewListInput(
    videoId = videoId,
    pagination = OffsetPagination.build(limit, offset),
    sort = ReviewSortOrder.valueOf(sort?.name ?: ReviewSortOrder.NEWEST.name),
)
