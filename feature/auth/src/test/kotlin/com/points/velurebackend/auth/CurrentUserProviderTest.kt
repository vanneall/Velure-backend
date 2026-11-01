package com.points.velurebackend.auth

import com.points.velurebackend.auth.internal.AuthTestHelper.user
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import java.util.UUID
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
        val authenticatedUser = user()
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(authenticatedUser, null, emptyList())

        assertEquals(authenticatedUser.id, provider.idOrNull())
        assertEquals(authenticatedUser.id, provider.requireId())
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
    fun `null user id is returned as null`() {
        val authenticatedUser = user(id = null)
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(authenticatedUser, null, emptyList())

        assertNull(provider.idOrNull())
    }
}
