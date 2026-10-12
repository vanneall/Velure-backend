package com.points.velurebackend.user.internal.domain.errors

internal class UserException(
    val errorCode: UserErrorCode,
    override val message: String
) : RuntimeException(message)
