package com.points.velurebackend.user.internal.data

import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.data.UserRepository
import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.dao.DataIntegrityViolationException
import java.util.Optional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class UserProfileDatasourceTest {
    private val users = mock<UserRepository>()
    private val datasource = UserProfileDatasource(users)
    private val id = UUID.randomUUID()
    private val user = UserEntity(id, "John", "Doe", "j@example.org", "hash")
    private val input = UpdateUserProfileInput(id, "Jane", "Smith", "s@example.org")

    @Test
    fun `missing user is reported on all profile operations`() {
        whenever(users.findById(id)).thenReturn(Optional.empty())
        assertNull(datasource.getProfile(id))
        assertEquals(UserProfileUpdateResult.UserNotFound, datasource.updateProfile(input))
        assertNull(datasource.updateImageUrl(id, ProfileImageKind.AVATAR, null))
        assertNull(datasource.updateImageObjectKey(id, ProfileImageKind.WALLPAPER, "key"))
        verify(users, never()).findIdByEmail(input.email)
    }

    @Test
    fun `another owner prevents all profile changes`() {
        whenever(users.findById(id)).thenReturn(Optional.of(user))
        whenever(users.findIdByEmail(input.email)).thenReturn(UUID.randomUUID())
        assertEquals(UserProfileUpdateResult.EmailAlreadyExists, datasource.updateProfile(input))
        assertEquals("John", user.firstName)
        assertEquals("Doe", user.lastName)
        assertEquals("j@example.org", user.email)
    }

    @Test
    fun `same owner can keep the email`() {
        whenever(users.findById(id)).thenReturn(Optional.of(user))
        whenever(users.findIdByEmail(user.email)).thenReturn(id)
        assertIs<UserProfileUpdateResult.Updated>(datasource.updateProfile(input.copy(email = user.email)))
    }

    @Test
    fun `database failure is propagated unchanged`() {
        val failure = DataIntegrityViolationException("database details")
        whenever(users.findById(id)).thenThrow(failure)
        assertSame(failure, assertFailsWith<DataIntegrityViolationException> { datasource.updateProfile(input) })
    }
}
