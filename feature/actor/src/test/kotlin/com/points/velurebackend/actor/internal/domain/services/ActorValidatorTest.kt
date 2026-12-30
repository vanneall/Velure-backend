package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.ActorTestHelper.actorInput
import com.points.velurebackend.actor.internal.assertActorError
import com.points.velurebackend.actor.internal.domain.models.ActorInput
import com.points.velurebackend.actor.internal.errors.ActorErrorCode
import com.points.velurebackend.actor.internal.errors.ActorFieldError
import com.points.velurebackend.actor.internal.errors.ActorValidationException
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class ActorValidatorTest {
    private val validator = ActorValidator()
    private val input = actorInput()

    @Test
    fun `valid input passes validation`() {
        validator.validate(input)
    }

    @Test
    fun `birth country and city are optional`() {
        validator.validate(input.copy(birthInfo = input.birthInfo.copy(country = null, city = null)))
    }

    @Test
    fun `blank full name is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_FULL_NAME,
            input.copy(fullName = "   "),
        )
    }

    @Test
    fun `too long full name is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_FULL_NAME,
            input.copy(fullName = "a".repeat(256)),
        )
    }

    @Test
    fun `blank country is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_BIRTH_COUNTRY,
            input.copy(birthInfo = input.birthInfo.copy(country = " ")),
        )
    }

    @Test
    fun `too long country is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_BIRTH_COUNTRY,
            input.copy(birthInfo = input.birthInfo.copy(country = "a".repeat(101))),
        )
    }

    @Test
    fun `city without country is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_BIRTH_CITY,
            input.copy(birthInfo = input.birthInfo.copy(country = null, city = "Toronto")),
        )
    }

    @Test
    fun `blank city is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_BIRTH_CITY,
            input.copy(birthInfo = input.birthInfo.copy(city = " ")),
        )
    }

    @Test
    fun `too long city is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_BIRTH_CITY,
            input.copy(birthInfo = input.birthInfo.copy(city = "a".repeat(101))),
        )
    }

    @Test
    fun `too long biography is rejected`() {
        assertInvalid(
            ActorErrorCode.BIOGRAPHY_TOO_LONG,
            input.copy(biography = "a".repeat(5001)),
        )
    }

    @Test
    fun `birth before 1900 is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_BIRTH_DATE,
            input.copy(birthInfo = input.birthInfo.copy(date = LocalDate.of(1899, 12, 31))),
        )
    }

    @Test
    fun `future birth date is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_BIRTH_DATE,
            input.copy(birthInfo = input.birthInfo.copy(date = LocalDate.now().plusDays(1))),
        )
    }

    @Test
    fun `birth in a future year is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_BIRTH_DATE,
            input.copy(birthInfo = input.birthInfo.copy(date = LocalDate.now().plusYears(1))),
        )
    }

    @Test
    fun `filmography start before 1800 is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_FILMOGRAPHY_START_YEAR,
            input.copy(filmography = input.filmography.copy(startedYear = 1799)),
        )
    }

    @Test
    fun `filmography start in a future year is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_FILMOGRAPHY_START_YEAR,
            input.copy(filmography = input.filmography.copy(startedYear = LocalDate.now().year + 1)),
        )
    }

    @Test
    fun `filmography end before 1800 is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_FILMOGRAPHY_END_YEAR,
            input.copy(filmography = input.filmography.copy(endedYear = 1799)),
        )
    }

    @Test
    fun `filmography end in a future year is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_FILMOGRAPHY_END_YEAR,
            input.copy(filmography = input.filmography.copy(endedYear = LocalDate.now().year + 1)),
        )
    }

    @Test
    fun `inverted filmography years is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_FILMOGRAPHY_YEARS,
            input.copy(filmography = input.filmography.copy(startedYear = 2020, endedYear = 2010)),
        )
    }

    @Test
    fun `unsupported avatar scheme is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_AVATAR_URL,
            input.copy(avatarUrl = "ftp://example.com/avatar.jpg"),
        )
    }

    @Test
    fun `malformed avatar URI is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_AVATAR_URL,
            input.copy(avatarUrl = "https://example.com/a b"),
        )
    }

    @Test
    fun `relative avatar URI is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_AVATAR_URL,
            input.copy(avatarUrl = "/avatar.jpg"),
        )
    }

    @Test
    fun `too long avatar URL is rejected`() {
        assertInvalid(
            ActorErrorCode.INVALID_AVATAR_URL,
            input.copy(avatarUrl = "https://example.com/" + "a".repeat(2029)),
        )
    }

    @Test
    fun `all invalid fields are reported once in validation order`() {
        val invalid = input.copy(
            fullName = " ",
            birthInfo = input.birthInfo.copy(date = LocalDate.now().plusDays(1), country = " ", city = " "),
            biography = "a".repeat(5001),
            filmography = input.filmography.copy(startedYear = LocalDate.now().year + 1, endedYear = 1799),
            avatarUrl = "bad url".repeat(300),
        )

        val exception = assertActorError<ActorValidationException>(ActorErrorCode.VALIDATION_FAILED) {
            validator.validate(invalid)
        }

        assertEquals(
            listOf(
                ActorFieldError("full_name", ActorErrorCode.INVALID_FULL_NAME),
                ActorFieldError("birth_info.country", ActorErrorCode.INVALID_BIRTH_COUNTRY),
                ActorFieldError("birth_info.city", ActorErrorCode.INVALID_BIRTH_CITY),
                ActorFieldError("birth_info.date", ActorErrorCode.INVALID_BIRTH_DATE),
                ActorFieldError("biography", ActorErrorCode.BIOGRAPHY_TOO_LONG),
                ActorFieldError("filmography.started_year", ActorErrorCode.INVALID_FILMOGRAPHY_START_YEAR),
                ActorFieldError("filmography.ended_year", ActorErrorCode.INVALID_FILMOGRAPHY_END_YEAR),
                ActorFieldError("avatar_url", ActorErrorCode.INVALID_AVATAR_URL),
            ),
            exception.fieldErrors,
        )
    }

    private fun assertInvalid(code: ActorErrorCode, invalidInput: ActorInput) {
        val exception = assertActorError<ActorValidationException>(code) { validator.validate(invalidInput) }
        val fields = when (code) {
            ActorErrorCode.INVALID_FULL_NAME -> listOf("full_name")
            ActorErrorCode.INVALID_BIRTH_COUNTRY -> listOf("birth_info.country")
            ActorErrorCode.INVALID_BIRTH_CITY -> listOf("birth_info.city")
            ActorErrorCode.INVALID_BIRTH_DATE -> listOf("birth_info.date")
            ActorErrorCode.BIOGRAPHY_TOO_LONG -> listOf("biography")
            ActorErrorCode.INVALID_FILMOGRAPHY_START_YEAR -> listOf("filmography.started_year")
            ActorErrorCode.INVALID_FILMOGRAPHY_END_YEAR -> listOf("filmography.ended_year")
            ActorErrorCode.INVALID_FILMOGRAPHY_YEARS -> listOf("filmography.started_year", "filmography.ended_year")
            ActorErrorCode.INVALID_AVATAR_URL -> listOf("avatar_url")
            else -> error("Unexpected validation code $code")
        }
        assertEquals(fields.map { ActorFieldError(it, code) }, exception.fieldErrors)
    }
}
