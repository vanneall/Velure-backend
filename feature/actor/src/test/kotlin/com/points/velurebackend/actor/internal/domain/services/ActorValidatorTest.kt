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
    fun `blank country is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(actorInput().copy(country = " "))
        }

        assertEquals("Country is invalid", exception.message)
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
            validator.validate(actorInput().copy(birthYear = 1899))
        }

        assertEquals("Birth year is invalid", exception.message)
    }

    @Test
    fun `birth date with another year is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                actorInput().copy(
                    birthYear = 1980,
                    birthDate = LocalDate.of(1981, 1, 1),
                )
            )
        }

        assertEquals("Birth date is invalid", exception.message)
    }

    @Test
    fun `future birth date is rejected`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                actorInput().copy(
                    birthYear = LocalDate.now().year,
                    birthDate = LocalDate.now().plusDays(1),
                )
            )
        }

        assertEquals("Birth date is invalid", exception.message)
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
