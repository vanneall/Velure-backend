package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.UploadProfileImageInput
import com.points.velurebackend.user.internal.errors.UserErrorCode
import com.points.velurebackend.user.internal.errors.UserErrorHost
import com.points.velurebackend.user.internal.errors.UserFieldError
import com.points.velurebackend.user.internal.errors.UserImageTooLargeException
import com.points.velurebackend.user.internal.errors.UserValidationException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

class UserValidatorTest {
    private val validator = UserValidator()
    private val id = UUID.randomUUID()
    private val profile = UpdateUserProfileInput(id, "John", "Doe", "j@example.org")
    private val image = UploadProfileImageInput(id, ProfileImageKind.AVATAR, "image/png", byteArrayOf())

    @Test
    fun `profile violations include every invalid field in order`() {
        val error = assertFailsWith<UserValidationException> {
            validator.normalizeProfile(profile.copy(firstName = " ", lastName = "a".repeat(256), email = "a@b"))
        }
        assertSame(UserErrorHost, error.errorHost)
        assertEquals("USER.INVALID_PROFILE", ErrorCodeFactory.create(error.errorHost, error.errorCode))
        assertEquals("Profile validation failed", error.message)
        assertEquals(listOf(
            UserFieldError("first_name", UserErrorCode.INVALID_FIRST_NAME),
            UserFieldError("last_name", UserErrorCode.INVALID_LAST_NAME),
            UserFieldError("email", UserErrorCode.INVALID_EMAIL),
        ), error.fieldErrors)
    }

    @Test
    fun `profile limits and single failures`() {
        val valid = profile.copy(firstName = "a".repeat(255), lastName = "b".repeat(255), email = "a".repeat(316) + "@b.c")
        assertEquals(valid, validator.normalizeProfile(valid))
        checkField("first_name", UserErrorCode.INVALID_FIRST_NAME) { validator.normalizeProfile(valid.copy(firstName = valid.firstName + "a")) }
        checkField("last_name", UserErrorCode.INVALID_LAST_NAME) { validator.normalizeProfile(profile.copy(lastName = " ")) }
        checkField("email", UserErrorCode.INVALID_EMAIL) { validator.normalizeProfile(valid.copy(email = valid.email + "a")) }
    }

    @Test
    fun `url rules cover syntax host scheme and encoded length`() {
        assertNull(validator.normalizeImageUrl(" "))
        assertEquals("https://a/%D0%B0", validator.normalizeImageUrl(" https://a/а "))
        checkField("url", UserErrorCode.INVALID_IMAGE_URL) { validator.normalizeImageUrl("http://[") }
        for (url in listOf("ftp://example.com", "https:/path")) {
            checkField("url", UserErrorCode.INVALID_IMAGE_HOST_OR_SCHEME) { validator.normalizeImageUrl(url) }
        }
        for (path in listOf("x".repeat(2048), "а".repeat(400))) {
            checkField("url", UserErrorCode.IMAGE_URL_TOO_LONG) { validator.normalizeImageUrl("https://a/$path") }
        }
    }

    @Test
    fun `file errors include all independent violations`() {
        val error = assertFailsWith<UserValidationException> { validator.validateImage(image.copy(contentType = null)) }
        assertEquals(listOf(
            UserFieldError("file", UserErrorCode.UNSUPPORTED_IMAGE_TYPE),
            UserFieldError("file", UserErrorCode.EMPTY_IMAGE),
        ), error.fieldErrors)
        checkField("file", UserErrorCode.EMPTY_IMAGE) { validator.validateImage(image) }
        checkField("file", UserErrorCode.UNSUPPORTED_IMAGE_TYPE) {
            validator.validateImage(image.copy(bytes = byteArrayOf(1), contentType = "text/plain"))
        }
        checkField("file", UserErrorCode.IMAGE_TYPE_MISMATCH) { validator.validateImage(image.copy(bytes = byteArrayOf(1))) }
    }

    @Test
    fun `file signatures and size boundary`() {
        val jpeg = byteArrayOf(-1, -40, -1)
        val png = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
        assertEquals("image/png", validator.validateImage(image.copy(bytes = png)))
        assertEquals("image/webp", validator.validateImage(image.copy(contentType = "IMAGE/WEBP; x", bytes = "RIFF0000WEBP".toByteArray())))
        val large = image.copy(contentType = "image/jpeg", bytes = jpeg.copyOf(10 * 1024 * 1024))
        assertEquals("image/jpeg", validator.validateImage(large))
        assertFailsWith<UserImageTooLargeException> { validator.validateImage(large.copy(bytes = large.bytes + 1.toByte())) }
    }

    private fun checkField(name: String, code: UserErrorCode, action: () -> Unit) {
        val error = assertFailsWith<UserValidationException>(block = action)
        assertEquals(listOf(UserFieldError(name, code)), error.fieldErrors)
        assertEquals(code.description, error.message)
    }
}
