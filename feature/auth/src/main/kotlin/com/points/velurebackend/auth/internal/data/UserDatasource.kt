package com.points.velurebackend.auth.internal.data

import com.points.velurebackend.auth.internal.domain.authorization.AuthUser
import com.points.velurebackend.auth.internal.domain.authorization.RegistrationInput
import com.points.velurebackend.auth.internal.errors.EmailAlreadyExistsException
import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
internal class UserDatasource(
    private val userRepository: UserRepository,
) {

    @Transactional(readOnly = true)
    fun existsByEmail(email: String): Boolean = userRepository.existsByEmail(email)

    @Transactional
    fun createUser(input: RegistrationInput, passwordHash: String): UUID =
        try {
            checkNotNull(userRepository.saveAndFlush(input.toEntity(passwordHash)).id)
        } catch (exception: DataIntegrityViolationException) {
            val violation = exception.cause as? ConstraintViolationException
            if (violation?.constraintName != "uk_users_email") throw exception
            throw EmailAlreadyExistsException(exception)
        }

    @Transactional(readOnly = true)
    fun findByEmail(email: String): AuthUser? = userRepository.findAuthUserByEmail(email)?.toAuthUser()

    @Transactional(readOnly = true)
    fun findTokenVersionById(id: UUID): Long? = userRepository.findTokenVersionById(id)

    @Transactional(readOnly = true)
    fun findPasswordHashById(id: UUID): String? = userRepository.findPasswordHashById(id)

    @Transactional
    fun recordFailedLoginAttempt(userId: UUID, maxAttempts: Int, lockedUntil: Instant): Boolean =
        userRepository.recordFailedLoginAttempt(
            id = userId,
            maxAttempts = maxAttempts,
            lockedUntil = lockedUntil,
        ) > 0

    @Transactional
    fun resetLoginState(userId: UUID): Boolean = userRepository.resetLoginState(id = userId) > 0

    @Transactional
    fun incrementTokenVersion(userId: UUID): Boolean = userRepository.incrementTokenVersion(id = userId) > 0

    @Transactional
    fun deleteUserById(userId: UUID): Boolean = userRepository.deleteUserById(id = userId) > 0
}

private fun RegistrationInput.toEntity(passwordHash: String) = UserEntity(
    firstName = firstName,
    lastName = lastName,
    email = email,
    passwordHash = passwordHash,
)

private fun AuthUserProjection.toAuthUser() = AuthUser(
    id = requireNotNull(id),
    passwordHash = passwordHash,
    lockedUntil = lockedUntil,
    tokenVersion = tokenVersion,
)
