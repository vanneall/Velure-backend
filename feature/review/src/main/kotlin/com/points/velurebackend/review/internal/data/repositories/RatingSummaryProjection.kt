package com.points.velurebackend.review.internal.data.repositories

import java.util.UUID

internal interface RatingSummaryProjection {
    val videoId: UUID
    val averageRating: Double
    val ratingsCount: Long
}
