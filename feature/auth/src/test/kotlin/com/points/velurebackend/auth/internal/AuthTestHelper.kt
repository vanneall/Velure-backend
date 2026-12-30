package com.points.velurebackend.auth.internal

import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.domain.authorization.AuthUser
import com.points.velurebackend.auth.internal.domain.authorization.AuthValidator
import com.points.velurebackend.auth.internal.domain.jwt.configuration.PasswordProperties
import java.time.Instant
import java.util.UUID

internal object AuthTestHelper {

    fun authValidator(minLength: Int = 8) = AuthValidator(PasswordProperties(minLength))

    val userId: UUID = UUID.fromString("8f6d1d7d-4ef5-4c9d-b2ba-4d9c3ef6b7e3")

    fun user(
        id: UUID? = userId,
        failedLoginAttempts: Int = 0,
        lockedUntil: Instant? = null,
        tokenVersion: Long = 0,
    ) = UserEntity(
        id = id,
        firstName = "John",
        lastName = "Doe",
        email = "john@example.com",
        passwordHash = "password-hash",
        failedLoginAttempts = failedLoginAttempts,
        lockedUntil = lockedUntil,
        tokenVersion = tokenVersion,
    )

    fun authUser(
        id: UUID = userId,
        lockedUntil: Instant? = null,
        tokenVersion: Long = 0,
    ) = AuthUser(
        id = id,
        passwordHash = "password-hash",
        lockedUntil = lockedUntil,
        tokenVersion = tokenVersion,
    )
}
