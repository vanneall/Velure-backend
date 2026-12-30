package com.points.velurebackend.auth.internal.domain.authorization

import com.points.velurebackend.auth.internal.domain.jwt.configuration.PasswordProperties
import com.points.velurebackend.auth.internal.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.errors.AuthFieldError
import com.points.velurebackend.auth.internal.errors.AuthValidationException
import org.springframework.stereotype.Component

@Component
internal class AuthValidator(
    private val passwordProperties: PasswordProperties,
) {
    fun validate(input: RegistrationInput) {
        val errors = registrationErrors(input)
        if (errors.isNotEmpty()) throw AuthValidationException(errors)
    }

    private fun registrationErrors(input: RegistrationInput): List<AuthFieldError> = buildList {
        if (!isValidName(input.firstName)) {
            add(AuthFieldError("first_name", AuthErrorCode.INVALID_FIRST_NAME))
        }
        if (!isValidName(input.lastName)) {
            add(AuthFieldError("last_name", AuthErrorCode.INVALID_LAST_NAME))
        }
        if (input.email.isBlank() || input.email.length > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matches(input.email)) {
            add(AuthFieldError("email", AuthErrorCode.INVALID_EMAIL))
        }

        val minimum = passwordProperties.minLength
        if (input.password.length < minimum) {
            val message = "Password must contain at least $minimum characters"
            add(AuthFieldError("password", AuthErrorCode.PASSWORD_TOO_SHORT, message))
        }
        if (!input.password.any(Char::isUpperCase)) {
            add(AuthFieldError("password", AuthErrorCode.PASSWORD_UPPERCASE_REQUIRED))
        }
        if (!input.password.any(Char::isDigit)) {
            add(AuthFieldError("password", AuthErrorCode.PASSWORD_DIGIT_REQUIRED))
        }
        if (input.passwordConfirmation.isEmpty() || input.passwordConfirmation != input.password) {
            add(AuthFieldError("password_confirmation", AuthErrorCode.PASSWORDS_DO_NOT_MATCH))
        }
    }

    private fun isValidName(name: String): Boolean =
        name.length <= MAX_NAME_LENGTH && NAME_PATTERN.matches(name)

    private companion object {
        const val MAX_NAME_LENGTH = 255
        const val MAX_EMAIL_LENGTH = 320
        val NAME_PATTERN = Regex(".*\\S.*")
        val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    }
}
