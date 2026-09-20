package com.points.velurebackend.auth.internal.domain.jwt.configuration

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("auth.jwt")
internal data class JwtProperties(
    val secret: String = "change-me-in-production-use-a-long-random-secret",
    val accessTokenTtl: Duration = Duration.ofMinutes(15),
    val refreshTokenTtl: Duration = Duration.ofDays(30)
)
