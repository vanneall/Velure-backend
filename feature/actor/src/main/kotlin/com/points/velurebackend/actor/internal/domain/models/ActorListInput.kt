package com.points.velurebackend.actor.internal.domain.models

import com.points.velurebackend.core.pagination.OffsetPagination
import java.time.LocalDate

internal data class ActorListInput(
    val pagination: OffsetPagination,
    val query: String?,
    val bornAfter: LocalDate? = null,
    val bornBefore: LocalDate? = null
)
