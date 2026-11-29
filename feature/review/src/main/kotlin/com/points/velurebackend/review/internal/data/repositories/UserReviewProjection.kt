package com.points.velurebackend.review.internal.data.repositories

import java.util.UUID

internal interface UserReviewProjection {
    val reviewId: UUID
    val videoId: UUID
    val rating: Short
    val comment: String?
}
