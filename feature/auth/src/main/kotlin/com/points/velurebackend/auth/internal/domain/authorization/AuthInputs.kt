package com.points.velurebackend.auth.internal.domain.authorization

import java.time.Instant
import java.util.UUID

internal data class RegistrationInput(
    val firstName: String,
    val lastName: String,
    val email: String,
    val password: String,
    val passwordConfirmation: String,
)

internal data class LoginInput(
    val email: String,
    val password: String,
)

internal data class DeleteAccountInput(
    val userId: UUID,
    val password: String,
)

internal data class AuthUser(
    val id: UUID,
    val passwordHash: String,
    val lockedUntil: Instant?,
    val tokenVersion: Long,
)
