package com.points.velurebackend.auth.internal.api.filters

import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenScheme
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenType
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.core.api.ApiHeaders
import io.github.oshai.kotlinlogging.KotlinLogging
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import org.slf4j.MDC
import java.util.UUID

internal class JwtFilter(
    private val jwt: JwtService,
    private val userDatasource: UserDatasource
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val authorizationHeader = request.getHeader(ApiHeaders.USER_AUTHORIZATION)

        if (authorizationHeader?.startsWith(JwtTokenScheme.BEARER_PREFIX) == true) {
            runCatching {
                val parsedToken = jwt.parse(
                    authorizationHeader.removePrefix(JwtTokenScheme.BEARER_PREFIX)
                )

                if (parsedToken.type == JwtTokenType.ACCESS) {
                    val userId = UUID.fromString(parsedToken.userId)
                    val tokenVersion = userDatasource.findTokenVersionById(id = userId)

                    if (tokenVersion == parsedToken.version) {
                        SecurityContextHolder.getContext().authentication =
                            UsernamePasswordAuthenticationToken(userId, null, emptyList())
                        jwtLogger.debug { "JWT authentication succeeded: user_id=$userId" }
                        MDC.put(USER_ID_MDC_KEY, userId.toString())
                    } else {
                        jwtLogger.warn { "JWT authentication failed: reason=revoked_or_unknown_user" }
                    }
                }
            }.onFailure {
                jwtLogger.warn {
                    "JWT authentication failed: reason=invalid_token, exception=${it::class.simpleName}"
                }
                SecurityContextHolder.clearContext()
            }
        }

        try {
            filterChain.doFilter(request, response)
        } finally {
            MDC.remove(USER_ID_MDC_KEY)
        }
    }

    private companion object {
        const val USER_ID_MDC_KEY = "user_id"
        val jwtLogger = KotlinLogging.logger {}
    }
}
