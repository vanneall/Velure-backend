package com.points.velurebackend.auth.internal.data

import com.points.velurebackend.auth.internal.assertAuthError
import com.points.velurebackend.auth.internal.domain.authorization.RegistrationInput
import com.points.velurebackend.auth.internal.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.errors.EmailAlreadyExistsException
import io.mockk.every
import io.mockk.mockk
import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class UserDatasourceTest {
    private val repository = mockk<UserRepository>()
    private val datasource = UserDatasource(repository)
    private val input = RegistrationInput("John", "Doe", "john@example.com", "Strong1Pass", "Strong1Pass")

    @Test
    fun `unique email constraint preserves original cause`() {
        val failure = violation("uk_users_email")
        every { repository.saveAndFlush(any<UserEntity>()) } throws failure

        val error = assertAuthError<EmailAlreadyExistsException>(AuthErrorCode.EMAIL_ALREADY_EXISTS) {
            datasource.createUser(input, "hash")
        }

        assertSame(failure, error.cause)
    }

    @Test
    fun `other constraints are not interpreted as email conflicts`() {
        val failure = violation("users_pkey")
        every { repository.saveAndFlush(any<UserEntity>()) } throws failure

        assertSame(failure, assertFailsWith<DataIntegrityViolationException> {
            datasource.createUser(input, "hash")
        })
    }

    private fun violation(name: String) = DataIntegrityViolationException(
        "write failed",
        ConstraintViolationException("constraint failed", SQLException(), name),
    )
}
