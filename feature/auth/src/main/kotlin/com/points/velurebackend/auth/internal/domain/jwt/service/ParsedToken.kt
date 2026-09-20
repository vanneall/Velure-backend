package com.points.velurebackend.auth.internal.domain.jwt.service

internal data class ParsedToken(
    val userId: String,
    val type: JwtTokenType,
    val version: Long
)
