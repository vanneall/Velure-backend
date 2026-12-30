package com.points.velurebackend.auth

import com.points.velurebackend.core.api.errors.MissingCurrentUserException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class CurrentUserProvider {

    fun idOrNull(): UUID? =
        SecurityContextHolder.getContext().authentication?.principal as? UUID

    fun requireId(): UUID = idOrNull()
        ?: throw MissingCurrentUserException()
}
