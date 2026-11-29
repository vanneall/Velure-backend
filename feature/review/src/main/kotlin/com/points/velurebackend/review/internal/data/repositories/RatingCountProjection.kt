package com.points.velurebackend.review.internal.data.repositories

internal interface RatingCountProjection {
    val rating: Short
    val ratingsCount: Long
}
