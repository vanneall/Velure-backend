package com.points.velurebackend.auth

import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class CurrentUserProvider {

    fun idOrNull(): UUID? =
        SecurityContextHolder.getContext().authentication?.principal as? UUID

    fun requireId(): UUID = requireNotNull(idOrNull()) { "Authentication required" }
}
