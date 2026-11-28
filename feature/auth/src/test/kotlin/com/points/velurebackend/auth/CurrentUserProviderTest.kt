package com.points.velurebackend.auth

import com.points.velurebackend.auth.internal.AuthTestHelper.userId
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CurrentUserProviderTest {

    private val provider = CurrentUserProvider()

    @AfterTest
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `id is returned for authenticated user`() {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(userId, null, emptyList())

        assertEquals(userId, provider.idOrNull())
        assertEquals(userId, provider.requireId())
    }

    @Test
    fun `null is returned without authentication`() {
        SecurityContextHolder.clearContext()

        assertNull(provider.idOrNull())
    }

    @Test
    fun `require id fails without authentication`() {
        SecurityContextHolder.clearContext()

        val exception = assertFailsWith<IllegalArgumentException> {
            provider.requireId()
        }

        assertEquals("Authentication required", exception.message)
    }

    @Test
    fun `non UUID principal is returned as null`() {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken("anonymous", null, emptyList())

        assertNull(provider.idOrNull())
    }
}
