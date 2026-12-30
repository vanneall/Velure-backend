package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.core.api.review.ReviewRegistry
import com.points.velurebackend.core.preview.PreviewService
import com.points.velurebackend.user.internal.data.UserProfileDatasource
import com.points.velurebackend.user.internal.data.UserProfileImageUpdateResult
import com.points.velurebackend.user.internal.data.UserProfileUpdateResult
import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import com.points.velurebackend.user.internal.domain.models.UpdateProfileImageUrlInput
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.UploadProfileImageInput
import com.points.velurebackend.user.internal.domain.models.UserProfileRecord
import com.points.velurebackend.user.internal.errors.UserEmailAlreadyExistsException
import com.points.velurebackend.user.internal.errors.UserErrorCode
import com.points.velurebackend.user.internal.errors.UserNotFoundException
import com.points.velurebackend.user.internal.errors.UserValidationException
import java.net.URI
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.dao.DataIntegrityViolationException

class UserProfileServiceTest {

    private val datasource: UserProfileDatasource = mock()
    private val previews: PreviewService = mock()
    private val reviews: ReviewRegistry = mock()
    private val service = UserProfileService(datasource, previews, reviews, UserValidator())

    @Test
    fun `returns current user profile`() {
        whenever(datasource.getProfile(USER_ID)).thenReturn(profile())

        val currentProfile = service.get(USER_ID)

        assertEquals(USER_ID, currentProfile.id)
        assertEquals("John", currentProfile.firstName)
        assertEquals("Doe", currentProfile.lastName)
        assertEquals("john@example.com", currentProfile.email)
        assertEquals("https://example.com/avatar.jpg", currentProfile.avatarUrl.toString())
        verifyNoInteractions(previews)
    }

    @Test
    fun `profile keeps wallpaper when avatar URL is unavailable`() {
        val avatar = UUID.randomUUID().toString()
        val wallpaper = UUID.randomUUID().toString()
        val url = URI("https://example.org/wallpaper")
        whenever(datasource.getProfile(USER_ID)).thenReturn(
            profile(avatarUrl = null).copy(avatarObjectKey = avatar, wallpaperObjectKey = wallpaper)
        )
        whenever(previews.createUrl(avatar, throwOnError = false)).thenReturn(null)
        whenever(previews.createUrl(wallpaper)).thenReturn(url)

        val result = service.get(USER_ID)

        assertNull(result.avatarUrl)
        assertEquals(url, result.wallpaperUrl)
        verify(previews).createUrl(avatar, throwOnError = false)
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

        val exception = assertThrows<UserEmailAlreadyExistsException> {
            service.update(updateInput(email = "taken@example.com"))
        }

        assertEquals(UserErrorCode.EMAIL_ALREADY_EXISTS, exception.errorCode)
    }

    @Test
    fun `rejects non-http avatar URL`() {
        val exception = assertThrows<UserValidationException> {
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

    @Test
    fun `missing user on profile and image operations`() {
        whenever(datasource.updateProfile(any())).thenReturn(UserProfileUpdateResult.UserNotFound)
        assertThrows<UserNotFoundException> { service.get(USER_ID) }
        assertThrows<UserNotFoundException> { service.update(updateInput()) }
        assertThrows<UserNotFoundException> {
            service.updateImageUrl(UpdateProfileImageUrlInput(USER_ID, ProfileImageKind.AVATAR, "https://example.com"))
        }
        assertThrows<UserNotFoundException> { service.removeImage(USER_ID, ProfileImageKind.WALLPAPER) }
        verifyNoInteractions(previews)
    }

    @Test
    fun `invalid profile and image do not reach storage`() {
        val error = assertThrows<UserValidationException> {
            service.update(updateInput("bad").copy(firstName = "", lastName = " "))
        }
        assertEquals(listOf("first_name", "last_name", "email"), error.fieldErrors.map { it.fieldName })
        assertThrows<UserValidationException> { service.uploadImage(upload.copy(bytes = byteArrayOf())) }
        verifyNoInteractions(datasource, previews)
    }

    @Test
    fun `concurrent email conflict is confirmed after rollback`() {
        val failure = DataIntegrityViolationException("database details")
        whenever(datasource.updateProfile(any())).thenThrow(failure)
        whenever(datasource.isEmailTakenByAnotherUser(updateInput())).thenReturn(true)
        val error = assertThrows<UserEmailAlreadyExistsException> { service.update(updateInput()) }
        assertSame(failure, error.cause)
    }

    @Test
    fun `unconfirmed integrity failure keeps original cause`() {
        val failure = DataIntegrityViolationException("database details")
        whenever(datasource.updateProfile(any())).thenThrow(failure)
        assertSame(failure, assertThrows<DataIntegrityViolationException> { service.update(updateInput()) })
    }

    private val upload = UploadProfileImageInput(
        USER_ID, ProfileImageKind.AVATAR, "image/jpeg", byteArrayOf(-1, -40, -1)
    )

    @Test
    fun `replacement signs the new avatar and existing wallpaper and removes the old avatar`() {
        val key = UUID.randomUUID().toString()
        val oldKey = "profiles/$USER_ID/avatar/old.jpg"
        val wallpaper = UUID.randomUUID().toString()
        val record = profile(avatarUrl = null).copy(avatarObjectKey = key, wallpaperObjectKey = wallpaper)
        val avatarUrl = URI("https://example.org/avatar")
        val wallpaperUrl = URI("https://example.org/wallpaper")
        whenever(previews.upload(any(), eq(upload.bytes))).thenReturn(key)
        whenever(datasource.updateImageObjectKey(USER_ID, upload.imageKind, key))
            .thenReturn(UserProfileImageUpdateResult(record, oldKey))
        whenever(previews.createUrl(key)).thenReturn(avatarUrl)
        whenever(previews.createUrl(wallpaper)).thenReturn(wallpaperUrl)

        val result = service.uploadImage(upload)

        assertEquals(avatarUrl, result.avatarUrl)
        assertEquals(wallpaperUrl, result.wallpaperUrl)
        verify(previews).delete(oldKey)
    }

    @Test
    fun `profile uploads use distinct image ids even for the same user and bytes`() {
        val ids = argumentCaptor<UUID>()
        whenever(previews.upload(any(), eq(upload.bytes))).thenAnswer { it.getArgument<UUID>(0).toString() }
        whenever(datasource.updateImageObjectKey(any(), any(), any()))
            .thenReturn(UserProfileImageUpdateResult(profile(), null))

        service.uploadImage(upload)
        service.uploadImage(upload.copy(imageKind = ProfileImageKind.WALLPAPER))
        service.uploadImage(upload)

        verify(previews, times(3)).upload(ids.capture(), eq(upload.bytes))
        assertEquals(3, ids.allValues.distinct().size)
    }

    @Test
    fun `uploaded object is removed when user disappeared`() {
        whenever(previews.upload(any(), eq(upload.bytes))).thenReturn("key")
        assertThrows<UserNotFoundException> { service.uploadImage(upload) }
        verify(previews).delete("key")
    }

    @Test
    fun `cleanup failure does not mask failed image update`() {
        val failure = IllegalStateException("write failed")
        whenever(previews.upload(any(), eq(upload.bytes))).thenReturn("key")
        whenever(datasource.updateImageObjectKey(USER_ID, upload.imageKind, "key")).thenThrow(failure)
        whenever(previews.delete("key")).thenThrow(IllegalStateException("delete failed"))
        assertSame(failure, assertThrows<IllegalStateException> { service.uploadImage(upload) })
        verify(previews).delete("key")
    }

    @Test
    fun `upload failure prevents database update`() {
        val failure = IllegalStateException("upload failed")
        whenever(previews.upload(any(), eq(upload.bytes))).thenThrow(failure)
        assertSame(failure, assertThrows<IllegalStateException> { service.uploadImage(upload) })
        verifyNoInteractions(datasource)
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
