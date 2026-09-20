package com.points.velurebackend.auth.internal.domain.jwt.service

internal data class TokenPair(
    val accessToken: String,
    val refreshToken: String
)
