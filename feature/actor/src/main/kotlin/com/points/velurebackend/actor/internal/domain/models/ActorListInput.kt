package com.points.velurebackend.actor.internal.domain.models

import java.time.LocalDate

internal data class ActorListInput(
    val page: Int,
    val size: Int,
    val query: String?,
    val bornAfter: LocalDate? = null,
    val bornBefore: LocalDate? = null
)
