package com.points.velurebackend.review.internal.domain.errors

internal class ReviewException(
    val errorCode: ReviewErrorCode,
    override val message: String
) : RuntimeException(message)
