package com.points.velurebackend.auth.internal.domain.jwt.service

import java.util.UUID

internal data class JwtTokenData(
    val userId: UUID,
    val tokenVersion: Long
)
