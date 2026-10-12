package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.user.internal.domain.errors.UserErrorCode
import com.points.velurebackend.user.internal.domain.errors.UserException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant
import java.util.Optional
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UserProfileServiceTest {

    private val users: UserRepository = mock()
    private val service = UserProfileService(users)

    @Test
    fun `returns current user profile`() {
        val user = user()
        whenever(users.findById(USER_ID)).thenReturn(Optional.of(user))

        val profile = service.get(USER_ID)

        assertEquals(USER_ID, profile.id)
        assertEquals("John", profile.firstName)
        assertEquals("Doe", profile.lastName)
        assertEquals("john@example.com", profile.email)
        assertEquals("https://example.com/avatar.jpg", profile.avatarUrl.toString())
    }

    @Test
    fun `updates and normalizes profile fields`() {
        val user = user()
        whenever(users.findById(USER_ID)).thenReturn(Optional.of(user))
        whenever(users.findByEmail("new@example.com")).thenReturn(null)
        whenever(users.save(any())).thenAnswer { it.getArgument(0) }

        val profile = service.update(
            userId = USER_ID,
            firstName = " Jane ",
            lastName = " Smith ",
            email = " NEW@EXAMPLE.COM ",
            avatarUrl = "   "
        )

        val saved = argumentCaptor<UserEntity>()
        verify(users).save(saved.capture())
        assertEquals("Jane", saved.firstValue.firstName)
        assertEquals("Smith", saved.firstValue.lastName)
        assertEquals("new@example.com", saved.firstValue.email)
        assertNull(saved.firstValue.avatarUrl)
        assertEquals("new@example.com", profile.email)
        assertNull(profile.avatarUrl)
    }

    @Test
    fun `rejects email owned by another user`() {
        whenever(users.findById(USER_ID)).thenReturn(Optional.of(user()))
        whenever(users.findByEmail("taken@example.com")).thenReturn(user(OTHER_USER_ID))

        val exception = assertThrows<UserException> {
            service.update(USER_ID, "John", "Doe", "taken@example.com", null)
        }

        assertEquals(UserErrorCode.EMAIL_ALREADY_EXISTS, exception.errorCode)
    }

    @Test
    fun `rejects non-http avatar URL`() {
        whenever(users.findById(USER_ID)).thenReturn(Optional.of(user()))

        val exception = assertThrows<UserException> {
            service.update(USER_ID, "John", "Doe", "john@example.com", "javascript:alert(1)")
        }

        assertEquals(UserErrorCode.INVALID_PROFILE, exception.errorCode)
    }

    private fun user(id: UUID = USER_ID) = UserEntity(
        id = id,
        firstName = "John",
        lastName = "Doe",
        email = "john@example.com",
        passwordHash = "password-hash",
        avatarUrl = "https://example.com/avatar.jpg",
        createdAt = Instant.parse("2026-10-12T10:00:00Z"),
        updatedAt = Instant.parse("2026-10-12T10:00:00Z")
    )

    private companion object {
        val USER_ID: UUID = UUID.fromString("8f6d1d7d-4ef5-4c9d-b2ba-4d9c3ef6b7e3")
        val OTHER_USER_ID: UUID = UUID.fromString("8f6d1d7d-4ef5-4c9d-b2ba-4d9c3ef6b7e4")
    }
}
