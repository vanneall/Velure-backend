package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorRequest
import com.points.velurebackend.actor.internal.domain.models.ActorInput
import com.points.velurebackend.actor.internal.domain.models.ActorBirthInput
import com.points.velurebackend.actor.internal.domain.models.ActorFilmographyInput
import com.points.velurebackend.actor.internal.domain.models.ActorUpdateInput
import java.util.UUID

internal fun ActorRequest.toInput() = ActorInput(
    fullName = fullName,
    birthInfo = ActorBirthInput(
        date = birthInfo.date,
        country = birthInfo.country,
        city = birthInfo.city,
    ),
    filmography = ActorFilmographyInput(
        videoIds = filmography.videoIds.toList(),
        startedYear = filmography.startedYear,
        endedYear = filmography.endedYear,
    ),
    biography = biography,
    avatarUrl = avatarUrl?.toString(),
)

internal fun ActorRequest.toUpdateInput(actorId: UUID) = ActorUpdateInput(
    id = actorId,
    actor = toInput(),
)
