package com.points.velurebackend.core.logging

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import com.points.velurebackend.core.api.ApiHeaders
import io.github.oshai.kotlinlogging.KotlinLogging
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
        val startedAt = System.nanoTime()

        requestLogger.info {
            "Request started: method=${request.method}, uri=${request.requestURI}"
        }

        try {
            filterChain.doFilter(request, response)
        } finally {
            val durationMillis = (System.nanoTime() - startedAt) / NANOS_PER_MILLISECOND

            requestLogger.info {
                "Request finished: method=${request.method}, uri=${request.requestURI}, " +
                    "status=${response.status}, duration_ms=$durationMillis"
            }

            MDC.remove(TRACE_ID_MDC_KEY)
        }
    }

    companion object {

        private val requestLogger = KotlinLogging.logger {}
        private const val TRACE_ID_MDC_KEY = "trace_id"
        private const val NANOS_PER_MILLISECOND = 1_000_000
    }
}
