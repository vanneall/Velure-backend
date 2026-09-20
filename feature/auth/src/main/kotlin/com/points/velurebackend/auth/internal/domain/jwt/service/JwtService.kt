package com.points.velurebackend.auth.internal.domain.jwt.service

import com.points.velurebackend.auth.internal.domain.jwt.configuration.JwtProperties
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Service
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.util.Date

@Service
internal class JwtService(
    private val properties: JwtProperties
) {

    private val signingKey = Keys.hmacShaKeyFor(
        properties.secret.toByteArray(StandardCharsets.UTF_8)
    )

    fun access(tokenData: JwtTokenData): String {
        return create(tokenData, JwtTokenType.ACCESS, properties.accessTokenTtl)
    }

    fun refresh(tokenData: JwtTokenData): String {
        return create(tokenData, JwtTokenType.REFRESH, properties.refreshTokenTtl)
    }

    fun parse(token: String): ParsedToken {
        val claims = Jwts.parser()
            .verifyWith(signingKey)
            .build()
            .parseSignedClaims(token)
            .payload

        return ParsedToken(
            userId = claims.subject,
            type = JwtTokenType.valueOf(
                claims[TOKEN_TYPE_CLAIM, String::class.java]
            ),
            version = (claims[TOKEN_VERSION_CLAIM] as Number).toLong()
        )
    }

    private fun create(
        tokenData: JwtTokenData,
        type: JwtTokenType,
        ttl: Duration
    ): String {
        val now = Instant.now()

        return Jwts.builder()
            .subject(tokenData.userId.toString())
            .claim(TOKEN_TYPE_CLAIM, type.name)
            .claim(TOKEN_VERSION_CLAIM, tokenData.tokenVersion)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(ttl)))
            .signWith(signingKey)
            .compact()
    }

    private companion object {
        const val TOKEN_TYPE_CLAIM = "type"
        const val TOKEN_VERSION_CLAIM = "version"
    }
}
