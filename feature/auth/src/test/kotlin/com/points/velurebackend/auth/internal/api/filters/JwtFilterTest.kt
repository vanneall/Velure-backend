package com.points.velurebackend.auth.internal.api.filters

import com.points.velurebackend.auth.internal.AuthTestHelper.user
import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtTokenType
import com.points.velurebackend.auth.internal.domain.jwt.service.ParsedToken
import com.points.velurebackend.core.api.ApiHeaders
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import jakarta.servlet.FilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JwtFilterTest {

    private val jwt = mockk<JwtService>()
    private val userDatasource = mockk<UserDatasource>()
    private val chain = mockk<FilterChain>()
    private val filter = JwtFilter(jwt, userDatasource)
    private val user = user()

    @AfterTest
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `valid access token authenticates user`() {
        val request = requestWithToken("access-token")
        val response = MockHttpServletResponse()
        every { jwt.parse("access-token") } returns ParsedToken(
            userId = user.id.toString(),
            type = JwtTokenType.ACCESS,
            version = user.tokenVersion,
        )
        every { userDatasource.findTokenVersionById(requireNotNull(user.id)) } returns user.tokenVersion
        every { chain.doFilter(request, response) } just runs

        filter.doFilter(request, response, chain)

        assertEquals(user.id, SecurityContextHolder.getContext().authentication?.principal)
        verify { chain.doFilter(request, response) }
    }

    @Test
    fun `refresh token does not authenticate user`() {
        val request = requestWithToken("refresh-token")
        val response = MockHttpServletResponse()
        every { jwt.parse("refresh-token") } returns ParsedToken(
            userId = user.id.toString(),
            type = JwtTokenType.REFRESH,
            version = user.tokenVersion,
        )
        every { chain.doFilter(request, response) } just runs

        filter.doFilter(request, response, chain)

        assertNull(SecurityContextHolder.getContext().authentication)
        verify(exactly = 0) { userDatasource.findTokenVersionById(any()) }
        verify { chain.doFilter(request, response) }
    }

    @Test
    fun `revoked token does not authenticate user`() {
        val request = requestWithToken("access-token")
        val response = MockHttpServletResponse()
        every { jwt.parse("access-token") } returns ParsedToken(
            userId = user.id.toString(),
            type = JwtTokenType.ACCESS,
            version = user.tokenVersion + 1,
        )
        every { userDatasource.findTokenVersionById(requireNotNull(user.id)) } returns user.tokenVersion
        every { chain.doFilter(request, response) } just runs

        filter.doFilter(request, response, chain)

        assertNull(SecurityContextHolder.getContext().authentication)
        verify { chain.doFilter(request, response) }
    }

    @Test
    fun `invalid token is ignored and request continues`() {
        val request = requestWithToken("invalid-token")
        val response = MockHttpServletResponse()
        every { jwt.parse("invalid-token") } throws IllegalArgumentException("Invalid token")
        every { chain.doFilter(request, response) } just runs

        filter.doFilter(request, response, chain)

        assertNull(SecurityContextHolder.getContext().authentication)
        verify { chain.doFilter(request, response) }
    }

    @Test
    fun `request without authorization header continues anonymously`() {
        val request = MockHttpServletRequest()
        val response = MockHttpServletResponse()
        every { chain.doFilter(request, response) } just runs

        filter.doFilter(request, response, chain)

        assertNull(SecurityContextHolder.getContext().authentication)
        verify(exactly = 0) { jwt.parse(any()) }
        verify { chain.doFilter(request, response) }
    }

    private fun requestWithToken(token: String) = MockHttpServletRequest().apply {
        addHeader(ApiHeaders.USER_AUTHORIZATION, "Bearer $token")
    }
}
