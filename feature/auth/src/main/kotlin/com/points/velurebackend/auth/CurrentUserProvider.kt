package com.points.velurebackend.auth

import com.points.velurebackend.auth.internal.data.UserEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class CurrentUserProvider {

    fun idOrNull(): UUID? =
        (SecurityContextHolder.getContext().authentication?.principal as? UserEntity)?.id

    fun requireId(): UUID = requireNotNull(idOrNull()) { "Authentication required" }
}
