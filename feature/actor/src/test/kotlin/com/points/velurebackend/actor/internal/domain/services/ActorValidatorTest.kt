package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.ActorTestHelper.actorInput
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class ActorValidatorTest {

    private val validator = ActorValidator()

    @Test
    fun `valid input passes validation`() {
        assertSame(Unit, runCatching { validator.validate(actorInput()) }.getOrThrow())
    }

    @Test
    fun `birth country and city are optional`() {
        assertSame(
            Unit,
            runCatching {
                validator.validate(actorInput().copy(birthInfo = actorInput().birthInfo.copy(country = null, city = null)))
            }.getOrThrow(),
        )
    }

    @Test
    fun `blank full name is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(fullName = "   "))
        }

        assertEquals("Full name is invalid", exception.message)
    }

    @Test
    fun `too long full name is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(fullName = "a".repeat(256)))
        }

        assertEquals("Full name is invalid", exception.message)
    }

    @Test
    fun `city without country is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(birthInfo = actorInput().birthInfo.copy(country = null, city = "Toronto")))
        }

        assertEquals("Birth city requires a valid country", exception.message)
    }

    @Test
    fun `too long biography is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(biography = "a".repeat(5001)))
        }

        assertEquals("Biography is too long", exception.message)
    }

    @Test
    fun `birth year outside allowed range is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(birthInfo = actorInput().birthInfo.copy(date = LocalDate.of(1899, 1, 1))))
        }

        assertEquals("Birth date is invalid", exception.message)
    }

    @Test
    fun `blank birth country is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(birthInfo = actorInput().birthInfo.copy(country = " ")))
        }

        assertEquals("Birth country is invalid", exception.message)
    }

    @Test
    fun `future birth date is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                actorInput().copy(
                    birthInfo = actorInput().birthInfo.copy(date = LocalDate.now().plusDays(1)),
                )
            )
        }

        assertEquals("Birth date is invalid", exception.message)
    }

    @Test
    fun `filmography end cannot precede start`() {
        val input = actorInput()
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                input.copy(filmography = input.filmography.copy(startedYear = 2020, endedYear = 2010))
            )
        }

        assertEquals("Filmography years are invalid", exception.message)
    }

    @Test
    fun `invalid avatar scheme is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(avatarUrl = "ftp://example.com/avatar.jpg"))
        }

        assertEquals("Avatar URL is invalid", exception.message)
    }

    @Test
    fun `too long avatar url is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(avatarUrl = "https://example.com/${"a".repeat(2040)}"))
        }

        assertEquals("Avatar URL is invalid", exception.message)
    }
}
