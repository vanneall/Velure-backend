package com.points.velurebackend.auth.internal.domain.errors

internal class AuthException(
    val errorCode: AuthErrorCode,
    override val message: String
) : IllegalArgumentException(message)
