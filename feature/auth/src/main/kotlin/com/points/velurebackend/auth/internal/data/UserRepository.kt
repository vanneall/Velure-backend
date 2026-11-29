package com.points.velurebackend.auth.internal.data

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface UserRepository : JpaRepository<UserEntity, UUID> {

    fun findByEmail(email: String): UserEntity?

    fun existsByEmail(email: String): Boolean

    @Query("SELECT user.id FROM UserEntity user WHERE user.email = :email")
    fun findIdByEmail(@Param("email") email: String): UUID?

    @Query("SELECT user.tokenVersion FROM UserEntity user WHERE user.id = :id")
    fun findTokenVersionById(@Param("id") id: UUID): Long?

    @Query(
        """
            SELECT user.id AS id,
                   user.passwordHash AS passwordHash,
                   user.lockedUntil AS lockedUntil,
                   user.tokenVersion AS tokenVersion
            FROM UserEntity user
            WHERE user.email = :email
        """
    )
    fun findAuthUserByEmail(@Param("email") email: String): AuthUserProjection?

    @Query("SELECT user.passwordHash FROM UserEntity user WHERE user.id = :id")
    fun findPasswordHashById(@Param("id") id: UUID): String?

    @Modifying
    @Query(
        """
            UPDATE UserEntity user
            SET user.failedLoginAttempts =
                    CASE WHEN user.failedLoginAttempts + 1 >= :maxAttempts THEN 0
                         ELSE user.failedLoginAttempts + 1 END,
                user.lockedUntil =
                    CASE WHEN user.failedLoginAttempts + 1 >= :maxAttempts THEN :lockedUntil
                         ELSE user.lockedUntil END
            WHERE user.id = :id
        """
    )
    fun recordFailedLoginAttempt(
        @Param("id") id: UUID,
        @Param("maxAttempts") maxAttempts: Int,
        @Param("lockedUntil") lockedUntil: java.time.Instant,
    ): Int

    @Modifying
    @Query(
        """
            UPDATE UserEntity user
            SET user.failedLoginAttempts = 0,
                user.lockedUntil = NULL
            WHERE user.id = :id
        """
    )
    fun resetLoginState(@Param("id") id: UUID): Int

    @Modifying
    @Query("UPDATE UserEntity user SET user.tokenVersion = user.tokenVersion + 1 WHERE user.id = :id")
    fun incrementTokenVersion(@Param("id") id: UUID): Int

    @Modifying
    @Query("DELETE FROM UserEntity user WHERE user.id = :id")
    fun deleteUserById(@Param("id") id: UUID): Int
}

interface AuthUserProjection {
    val id: UUID
    val passwordHash: String
    val lockedUntil: java.time.Instant?
    val tokenVersion: Long
}
