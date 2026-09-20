package com.points.velurebackend.auth.internal.data

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

internal interface UserRepository : JpaRepository<UserEntity, UUID> {

    fun findByEmail(email: String): UserEntity?

    fun existsByEmail(email: String): Boolean
}
