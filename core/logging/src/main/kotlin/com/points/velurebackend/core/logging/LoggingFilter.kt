package com.points.velurebackend.core.logging

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import com.points.velurebackend.core.api.ApiHeaders
import org.slf4j.MDC
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class LoggingFilter : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val traceId = request.getHeader(ApiHeaders.TRACE_ID)
            ?.takeIf(String::isNotBlank)
            ?: UUID.randomUUID().toString()

        MDC.put(TRACE_ID_MDC_KEY, traceId)
        response.setHeader(ApiHeaders.TRACE_ID, traceId)

        try {
            filterChain.doFilter(request, response)
        } finally {
            MDC.remove(TRACE_ID_MDC_KEY)
        }
    }

    private companion object {
        const val TRACE_ID_MDC_KEY = "trace_id"
    }
}
