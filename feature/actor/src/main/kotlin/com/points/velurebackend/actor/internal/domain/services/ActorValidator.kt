package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.domain.models.ActorInput
import com.points.velurebackend.actor.internal.errors.ActorErrorCode
import com.points.velurebackend.actor.internal.errors.ActorFieldError
import com.points.velurebackend.actor.internal.errors.ActorValidationException
import java.net.URI
import java.net.URISyntaxException
import java.time.LocalDate
import org.springframework.stereotype.Component

@Component
internal class ActorValidator {

    fun validate(input: ActorInput) = with(input) {
        val errors = mutableListOf<ActorFieldError>()
        val today = LocalDate.now()
        val country = birthInfo.country
        val city = birthInfo.city

        if (fullName.isBlank() || fullName.length > MAX_FULL_NAME_LENGTH) {
            errors += ActorFieldError("full_name", ActorErrorCode.INVALID_FULL_NAME)
        }
        if (country != null && (country.isBlank() || country.length > MAX_COUNTRY_LENGTH)) {
            errors += ActorFieldError("birth_info.country", ActorErrorCode.INVALID_BIRTH_COUNTRY)
        }
        if (city != null && (country == null || city.isBlank() || city.length > MAX_CITY_LENGTH)) {
            errors += ActorFieldError("birth_info.city", ActorErrorCode.INVALID_BIRTH_CITY)
        }
        if (birthInfo.date.year < MIN_BIRTH_YEAR || birthInfo.date.isAfter(today)) {
            errors += ActorFieldError("birth_info.date", ActorErrorCode.INVALID_BIRTH_DATE)
        }
        if (biography.length > MAX_BIOGRAPHY_LENGTH) {
            errors += ActorFieldError("biography", ActorErrorCode.BIOGRAPHY_TOO_LONG)
        }

        val start = filmography.startedYear
        val end = filmography.endedYear
        val years = MIN_FILM_YEAR..today.year
        if (start != null && start !in years) {
            errors += ActorFieldError("filmography.started_year", ActorErrorCode.INVALID_FILMOGRAPHY_START_YEAR)
        }
        if (end != null && end !in years) {
            errors += ActorFieldError("filmography.ended_year", ActorErrorCode.INVALID_FILMOGRAPHY_END_YEAR)
        }
        if (start != null && end != null && start in years && end in years && start > end) {
            errors += ActorFieldError("filmography.started_year", ActorErrorCode.INVALID_FILMOGRAPHY_YEARS)
            errors += ActorFieldError("filmography.ended_year", ActorErrorCode.INVALID_FILMOGRAPHY_YEARS)
        }
        if (avatarUrl != null && !isValidAvatarUrl(avatarUrl)) {
            errors += ActorFieldError("avatar_url", ActorErrorCode.INVALID_AVATAR_URL)
        }

        if (errors.isNotEmpty()) {
            val code = errors.map { it.errorCode }.distinct().singleOrNull() ?: ActorErrorCode.VALIDATION_FAILED
            throw ActorValidationException(code, fieldErrors = errors)
        }
    }

    private fun isValidAvatarUrl(url: String): Boolean {
        if (url.length > MAX_AVATAR_URL_LENGTH) return false
        return try {
            URI(url).scheme in AVATAR_URL_SCHEMES
        } catch (_: URISyntaxException) {
            false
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
