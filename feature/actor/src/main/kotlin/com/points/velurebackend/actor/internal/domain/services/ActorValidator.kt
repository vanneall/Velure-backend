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
        require(birthInfo.country == null || (birthInfo.country.isNotBlank() && birthInfo.country.length <= MAX_COUNTRY_LENGTH)) {
            "Birth country is invalid"
        }
        require(birthInfo.city == null || (birthInfo.country != null && birthInfo.city.isNotBlank() && birthInfo.city.length <= MAX_CITY_LENGTH)) {
            "Birth city requires a valid country"
        }
        require(biography.length <= MAX_BIOGRAPHY_LENGTH) {
            "Biography is too long"
        }
        require(birthInfo.date.year in MIN_BIRTH_YEAR..LocalDate.now().year && !birthInfo.date.isAfter(LocalDate.now())) {
            "Birth date is invalid"
        }
        require(filmography.startedYear == null || filmography.startedYear in MIN_FILM_YEAR..LocalDate.now().year) {
            "Filmography start year is invalid"
        }
        require(filmography.endedYear == null || filmography.endedYear in MIN_FILM_YEAR..LocalDate.now().year) {
            "Filmography end year is invalid"
        }
        require(filmography.startedYear == null || filmography.endedYear == null || filmography.startedYear <= filmography.endedYear) {
            "Filmography years are invalid"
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
        const val MIN_FILM_YEAR = 1800
        const val MAX_FULL_NAME_LENGTH = 255
        const val MAX_COUNTRY_LENGTH = 100
        const val MAX_CITY_LENGTH = 100
        const val MAX_BIOGRAPHY_LENGTH = 5000
        const val MAX_AVATAR_URL_LENGTH = 2048
        val AVATAR_URL_SCHEMES = setOf("http", "https")
    }
}
