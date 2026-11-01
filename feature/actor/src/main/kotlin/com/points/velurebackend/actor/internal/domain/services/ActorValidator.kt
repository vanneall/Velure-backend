package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.domain.models.ActorInput
import java.net.URI
import java.time.LocalDate
import org.springframework.stereotype.Component
import kotlin.jvm.Throws

@Component
internal class ActorValidator {

    @Throws(IllegalArgumentException::class)
    fun validate(input: ActorInput) = with(input) {
        require(fullName.trim().isNotEmpty() && fullName.length <= MAX_FULL_NAME_LENGTH) {
            "Full name is invalid"
        }
        require(country.trim().isNotEmpty() && country.length <= MAX_COUNTRY_LENGTH) {
            "Country is invalid"
        }
        require(biography.length <= MAX_BIOGRAPHY_LENGTH) {
            "Biography is too long"
        }
        require(birthYear in MIN_BIRTH_YEAR..LocalDate.now().year) {
            "Birth year is invalid"
        }
        birthDate?.let { birthDate ->
            require(birthDate.year == birthYear && !birthDate.isAfter(LocalDate.now())) {
                "Birth date is invalid"
            }
        }
        avatarUrl?.let { avatarUrl ->
            require(avatarUrl.length <= MAX_AVATAR_URL_LENGTH) {
                "Avatar URL is invalid"
            }
            val uri = runCatching { URI(avatarUrl) }.getOrNull()
            require(uri?.scheme in AVATAR_URL_SCHEMES) {
                "Avatar URL is invalid"
            }
        }
    }

    private companion object {
        const val MIN_BIRTH_YEAR = 1900
        const val MAX_FULL_NAME_LENGTH = 255
        const val MAX_COUNTRY_LENGTH = 100
        const val MAX_BIOGRAPHY_LENGTH = 5000
        const val MAX_AVATAR_URL_LENGTH = 2048
        val AVATAR_URL_SCHEMES = setOf("http", "https")
    }
}
