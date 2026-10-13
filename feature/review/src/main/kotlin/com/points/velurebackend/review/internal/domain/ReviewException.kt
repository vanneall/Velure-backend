package com.points.velurebackend.review.internal.domain

internal class ReviewException(
    val errorCode: ReviewErrorCode,
    override val message: String
) : RuntimeException(message)

internal enum class ReviewErrorCode {
    INVALID_REQUEST,
    VIDEO_NOT_FOUND
}
