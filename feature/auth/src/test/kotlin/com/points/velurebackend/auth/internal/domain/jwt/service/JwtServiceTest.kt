package com.points.velurebackend.auth.internal.domain.jwt.service

import com.points.velurebackend.auth.internal.domain.jwt.configuration.JwtProperties
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JwtServiceTest {

    private val userId = UUID.fromString("8f6d1d7d-4ef5-4c9d-b2ba-4d9c3ef6b7e3")
    private val tokenData = JwtTokenData(userId = userId, tokenVersion = 3)
    private val jwtService = JwtService(
        JwtProperties(
            secret = "test-secret-that-is-long-enough-for-hs256-key",
            accessTokenTtl = Duration.ofMinutes(15),
            refreshTokenTtl = Duration.ofDays(30)
        )
    )

    @Test
    fun `access token contains access type and token version`() {
        val token = jwtService.access(tokenData)

        val parsedToken = jwtService.parse(token)

        assertEquals(userId.toString(), parsedToken.userId)
        assertEquals(JwtTokenType.ACCESS, parsedToken.type)
        assertEquals(3, parsedToken.version)
    }

    @Test
    fun `refresh token contains refresh type and token version`() {
        val token = jwtService.refresh(tokenData)

        val parsedToken = jwtService.parse(token)

        assertEquals(userId.toString(), parsedToken.userId)
        assertEquals(JwtTokenType.REFRESH, parsedToken.type)
        assertEquals(3, parsedToken.version)
    }

    @Test
    fun `parse rejects token with invalid signature`() {
        val token = jwtService.access(tokenData)
        val tamperedToken = token.dropLast(1) + if (token.last() == 'a') 'b' else 'a'

        assertFailsWith<JwtException> {
            jwtService.parse(tamperedToken)
        }
    }

    @Test
    fun `parse rejects expired token`() {
        val expiredJwtService = JwtService(
            JwtProperties(
                secret = "test-secret-that-is-long-enough-for-hs256-key",
                accessTokenTtl = Duration.ZERO,
                refreshTokenTtl = Duration.ZERO
            )
        )

        val token = expiredJwtService.access(tokenData)

        assertFailsWith<ExpiredJwtException> {
            expiredJwtService.parse(token)
        }
    }
}
