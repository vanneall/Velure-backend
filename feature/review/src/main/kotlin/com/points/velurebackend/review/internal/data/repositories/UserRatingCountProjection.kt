package com.points.velurebackend.review.internal.data.repositories

internal interface UserRatingCountProjection {
    val rating: Short
    val ratingCount: Long
}
