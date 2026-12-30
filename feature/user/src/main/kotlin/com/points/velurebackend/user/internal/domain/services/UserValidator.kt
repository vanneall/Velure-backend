package com.points.velurebackend.user.internal.domain.services

import com.points.velurebackend.user.internal.domain.models.UpdateUserProfileInput
import com.points.velurebackend.user.internal.domain.models.UploadProfileImageInput
import com.points.velurebackend.user.internal.errors.UserErrorCode
import com.points.velurebackend.user.internal.errors.UserFieldError
import com.points.velurebackend.user.internal.errors.UserImageTooLargeException
import com.points.velurebackend.user.internal.errors.UserValidationException
import org.springframework.stereotype.Component
import java.net.URI

@Component
internal class UserValidator {

    fun normalizeProfile(input: UpdateUserProfileInput): UpdateUserProfileInput {
        val profile = input.copy(
            firstName = input.firstName.trim(),
            lastName = input.lastName.trim(),
            email = input.email.trim().lowercase(),
        )
        val errors = buildList {
            if (profile.firstName.length !in 1..MAX_NAME_LENGTH) {
                add(UserFieldError("first_name", UserErrorCode.INVALID_FIRST_NAME))
            }
            if (profile.lastName.length !in 1..MAX_NAME_LENGTH) {
                add(UserFieldError("last_name", UserErrorCode.INVALID_LAST_NAME))
            }
            if (profile.email.length > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matches(profile.email)) {
                add(UserFieldError("email", UserErrorCode.INVALID_EMAIL))
            }
        }
        if (errors.isNotEmpty()) throw UserValidationException(errors)
        return profile
    }

    fun normalizeImageUrl(value: String?): String? {
        val url = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        if (url.length > MAX_IMAGE_URL_LENGTH) invalidUrl(UserErrorCode.IMAGE_URL_TOO_LONG)
        val uri = try {
            URI.create(url)
        } catch (_: IllegalArgumentException) {
            invalidUrl(UserErrorCode.INVALID_IMAGE_URL)
        }
        if (uri.scheme !in ALLOWED_IMAGE_SCHEMES || uri.host.isNullOrBlank()) {
            invalidUrl(UserErrorCode.INVALID_IMAGE_HOST_OR_SCHEME)
        }
        val asciiUrl = uri.toASCIIString()
        if (asciiUrl.length > MAX_IMAGE_URL_LENGTH) invalidUrl(UserErrorCode.IMAGE_URL_TOO_LONG)
        return asciiUrl
    }

    private fun invalidUrl(code: UserErrorCode): Nothing =
        throw UserValidationException(listOf(UserFieldError("url", code)))

    fun validateImage(input: UploadProfileImageInput): String {
        if (input.bytes.size > MAX_IMAGE_SIZE_BYTES) throw UserImageTooLargeException()
        val type = input.contentType?.substringBefore(';')?.trim()?.lowercase()
        val errors = buildList {
            if (type !in SUPPORTED_IMAGE_TYPES) add(UserFieldError("file", UserErrorCode.UNSUPPORTED_IMAGE_TYPE))
            if (input.bytes.isEmpty()) {
                add(UserFieldError("file", UserErrorCode.EMPTY_IMAGE))
            } else if (type in SUPPORTED_IMAGE_TYPES && detectImageType(input.bytes) != type) {
                add(UserFieldError("file", UserErrorCode.IMAGE_TYPE_MISMATCH))
            }
        }
        if (errors.isNotEmpty()) throw UserValidationException(errors)
        return checkNotNull(type)
    }

    private fun detectImageType(bytes: ByteArray): String? = when {
        bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() -> "image/jpeg"
        bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(PNG_SIGNATURE) -> "image/png"
        bytes.size >= 12 && bytes.copyOfRange(0, 4).decodeToString() == "RIFF" &&
            bytes.copyOfRange(8, 12).decodeToString() == "WEBP" -> "image/webp"
        else -> null
    }

    private companion object {
        const val MAX_NAME_LENGTH = 255
        const val MAX_EMAIL_LENGTH = 320
        const val MAX_IMAGE_URL_LENGTH = 2_048
        const val MAX_IMAGE_SIZE_BYTES = 10 * 1024 * 1024
        val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val SUPPORTED_IMAGE_TYPES = setOf("image/jpeg", "image/png", "image/webp")
        val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        val ALLOWED_IMAGE_SCHEMES = setOf("http", "https")
    }
}
