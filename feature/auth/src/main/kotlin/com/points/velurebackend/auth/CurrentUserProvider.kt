package com.points.velurebackend.auth

import com.points.velurebackend.auth.internal.domain.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class CurrentUserProvider {

    fun idOrNull(): UUID? =
        SecurityContextHolder.getContext().authentication?.principal as? UUID

    fun requireId(): UUID = idOrNull()
        ?: throw AuthException(AuthErrorCode.ILLEGAL_ARGUMENT, "Authentication required")
}
