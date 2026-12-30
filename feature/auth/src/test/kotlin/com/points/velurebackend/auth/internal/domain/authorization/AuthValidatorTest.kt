package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.AuthTestHelper.authValidator
import com.points.velurebackend.auth.internal.assertAuthError
import com.points.velurebackend.auth.internal.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.errors.AuthFieldError
import com.points.velurebackend.auth.internal.errors.AuthValidationException
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthValidatorTest {
    private val validator = authValidator()
    private val valid = RegistrationInput("John", "Doe", "john@example.com", "Strong1Pass", "Strong1Pass")

    @Test
    fun `valid registration passes`() {
        validator.validate(valid)
    }

    @Test
    fun `registration returns every broken rule in stable order`() {
        val error = assertAuthError<AuthValidationException>(AuthErrorCode.VALIDATION_FAILED) {
            validator.validate(RegistrationInput(" ", "", "invalid", "weak", "different"))
        }

        assertEquals(
            listOf(
                AuthFieldError("first_name", AuthErrorCode.INVALID_FIRST_NAME),
                AuthFieldError("last_name", AuthErrorCode.INVALID_LAST_NAME),
                AuthFieldError("email", AuthErrorCode.INVALID_EMAIL),
                AuthFieldError("password", AuthErrorCode.PASSWORD_TOO_SHORT, "Password must contain at least 8 characters"),
                AuthFieldError("password", AuthErrorCode.PASSWORD_UPPERCASE_REQUIRED),
                AuthFieldError("password", AuthErrorCode.PASSWORD_DIGIT_REQUIRED),
                AuthFieldError("password_confirmation", AuthErrorCode.PASSWORDS_DO_NOT_MATCH),
            ),
            error.fieldErrors,
        )
    }

    @Test
    fun `configured minimum is used in the response`() {
        val message = "Password must contain at least 12 characters"
        val error = assertAuthError<AuthValidationException>(AuthErrorCode.PASSWORD_TOO_SHORT, message) {
            authValidator(12).validate(valid)
        }
        assertEquals(listOf(AuthFieldError("password", AuthErrorCode.PASSWORD_TOO_SHORT, message)), error.fieldErrors)
    }

    @Test
    fun `mismatched confirmation identifies the confirmation field`() {
        assertField(valid.copy(passwordConfirmation = "different"), "password_confirmation", AuthErrorCode.PASSWORDS_DO_NOT_MATCH)
    }

    @Test
    fun `empty confirmation cannot validate an empty password`() {
        val error = assertAuthError<AuthValidationException>(AuthErrorCode.VALIDATION_FAILED) {
            validator.validate(valid.copy(password = "", passwordConfirmation = ""))
        }
        assertEquals(AuthErrorCode.PASSWORDS_DO_NOT_MATCH, error.fieldErrors.last().errorCode)
    }

    @Test
    fun `registration accepts names and email at the length limits`() {
        val name = "a".repeat(255)
        val email = "a".repeat(64) + "@" + List(4) { "b".repeat(63) }.joinToString(".")
        assertEquals(320, email.length)
        validator.validate(valid.copy(firstName = name, lastName = name, email = email))
        assertField(valid.copy(email = email + "a"), "email", AuthErrorCode.INVALID_EMAIL)
    }

    @Test
    fun `names must contain non whitespace characters`() {
        assertField(valid.copy(firstName = "\t "), "first_name", AuthErrorCode.INVALID_FIRST_NAME)
        assertField(valid.copy(lastName = "  "), "last_name", AuthErrorCode.INVALID_LAST_NAME)
    }

    @Test
    fun `name lengths respect storage limits`() {
        assertField(valid.copy(firstName = "a".repeat(256)), "first_name", AuthErrorCode.INVALID_FIRST_NAME)
        assertField(valid.copy(lastName = "a".repeat(256)), "last_name", AuthErrorCode.INVALID_LAST_NAME)
    }

    @Test
    fun `blank malformed and oversized emails are rejected`() {
        for (email in listOf("", " ", "invalid", "@example.com", "a b@example.com", "a@@example.com", "a@localhost")) {
            assertField(valid.copy(email = email), "email", AuthErrorCode.INVALID_EMAIL)
        }
    }

    @Test
    fun `missing uppercase is a single password violation`() {
        assertField(valid.copy(password = "lowercase1", passwordConfirmation = "lowercase1"),
            "password", AuthErrorCode.PASSWORD_UPPERCASE_REQUIRED)
    }

    @Test
    fun `missing digit is a single password violation`() {
        assertField(valid.copy(password = "Uppercase", passwordConfirmation = "Uppercase"),
            "password", AuthErrorCode.PASSWORD_DIGIT_REQUIRED)
    }

    private fun assertField(input: RegistrationInput, name: String, code: AuthErrorCode) {
        val error = assertAuthError<AuthValidationException>(code) { validator.validate(input) }
        assertEquals(listOf(AuthFieldError(name, code)), error.fieldErrors)
    }
}
