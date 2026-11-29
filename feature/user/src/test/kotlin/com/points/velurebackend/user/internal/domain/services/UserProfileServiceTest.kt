package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.user.internal.data.UserProfileDatasource
import com.points.velurebackend.user.internal.data.ProfileImageStorage
import com.points.velurebackend.user.internal.data.UserProfileUpdateResult
import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.user.internal.domain.errors.UserErrorCode
import com.points.velurebackend.user.internal.domain.errors.UserException
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import com.points.velurebackend.user.internal.domain.models.UpdateProfileImageUrlInput
import com.points.velurebackend.user.internal.domain.models.UserProfileRecord
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UserProfileServiceTest {

    private val datasource: UserProfileDatasource = mock()
    private val imageStorage: ProfileImageStorage = mock()
    private val reviews: ReviewRegistry = mock()
    private val service = UserProfileService(datasource, imageStorage, reviews)

    @Test
    fun `returns current user profile`() {
        whenever(datasource.getProfile(USER_ID)).thenReturn(profile())

        val currentProfile = service.get(USER_ID)

        assertEquals(USER_ID, currentProfile.id)
        assertEquals("John", currentProfile.firstName)
        assertEquals("Doe", currentProfile.lastName)
        assertEquals("john@example.com", currentProfile.email)
        assertEquals("https://example.com/avatar.jpg", currentProfile.avatarUrl.toString())
    }

    @Test
    fun `updates and normalizes profile fields`() {
        val normalizedInput = argumentCaptor<UpdateUserProfileInput>()
        whenever(datasource.updateProfile(any())).thenAnswer { invocation ->
            val input = invocation.getArgument<UpdateUserProfileInput>(0)
            UserProfileUpdateResult.Updated(
                profile(
                    firstName = input.firstName,
                    lastName = input.lastName,
                    email = input.email,
                )
            )
        }

        val updatedProfile = service.update(
            UpdateUserProfileInput(
                userId = USER_ID,
                firstName = " Jane ",
                lastName = " Smith ",
                email = " NEW@EXAMPLE.COM ",
            )
        )

        verify(datasource).updateProfile(normalizedInput.capture())
        assertEquals("Jane", normalizedInput.firstValue.firstName)
        assertEquals("Smith", normalizedInput.firstValue.lastName)
        assertEquals("new@example.com", normalizedInput.firstValue.email)
        assertEquals("new@example.com", updatedProfile.email)
        assertEquals("https://example.com/avatar.jpg", updatedProfile.avatarUrl.toString())
    }

    @Test
    fun `rejects email owned by another user`() {
        whenever(datasource.updateProfile(any())).thenReturn(UserProfileUpdateResult.EmailAlreadyExists)

        val exception = assertThrows<UserException> {
            service.update(updateInput(email = "taken@example.com"))
        }

        assertEquals(UserErrorCode.EMAIL_ALREADY_EXISTS, exception.errorCode)
    }

    @Test
    fun `rejects non-http avatar URL`() {
        val exception = assertThrows<UserException> {
            service.updateImageUrl(
                UpdateProfileImageUrlInput(
                    userId = USER_ID,
                    imageKind = ProfileImageKind.AVATAR,
                    url = "javascript:alert(1)",
                )
            )
        }

        assertEquals(UserErrorCode.INVALID_PROFILE, exception.errorCode)
    }

    private fun profile(
        firstName: String = "John",
        lastName: String = "Doe",
        email: String = "john@example.com",
        avatarUrl: String? = "https://example.com/avatar.jpg",
    ) = UserProfileRecord(
        id = USER_ID,
        firstName = firstName,
        lastName = lastName,
        email = email,
        avatarUrl = avatarUrl,
        avatarObjectKey = null,
        wallpaperUrl = null,
        wallpaperObjectKey = null,
        createdAt = Instant.parse("2026-10-12T10:00:00Z"),
        updatedAt = Instant.parse("2026-10-12T10:00:00Z"),
    )

    private fun updateInput(
        email: String = "john@example.com",
    ) = UpdateUserProfileInput(
        userId = USER_ID,
        firstName = "John",
        lastName = "Doe",
        email = email,
    )

    private companion object {
        val USER_ID: UUID = UUID.fromString("8f6d1d7d-4ef5-4c9d-b2ba-4d9c3ef6b7e3")
    }
}
