package com.points.velurebackend.auth.internal.api.filters

import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenScheme
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenType
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.core.api.ApiHeaders
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID

internal class JwtFilter(
    private val jwt: JwtService,
    private val users: UserRepository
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
                    val user = users.findById(UUID.fromString(parsedToken.userId)).orElse(null)

                    if (user != null && user.tokenVersion == parsedToken.version) {
                        SecurityContextHolder.getContext().authentication =
                            UsernamePasswordAuthenticationToken(user, null, emptyList())
                    }
                }
            }.onFailure {
                SecurityContextHolder.clearContext()
            }
        }

        filterChain.doFilter(request, response)
    }
}
