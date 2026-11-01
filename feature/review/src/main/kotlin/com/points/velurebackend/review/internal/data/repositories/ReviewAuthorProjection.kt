package com.points.velurebackend.review.internal.data.repositories

import java.util.UUID

internal interface ReviewAuthorProjection {
    val userId: UUID
    val firstName: String
    val lastName: String
}
