package com.points.velurebackend.review.internal.domain.models

internal data class ReviewWithAuthor(
    val review: Review,
    val authorName: String,
)
