package com.points.velurebackend.auth.internal.domain.jwt.configuration

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("auth.password")
internal data class PasswordProperties(
    val minLength: Int = 8
)
