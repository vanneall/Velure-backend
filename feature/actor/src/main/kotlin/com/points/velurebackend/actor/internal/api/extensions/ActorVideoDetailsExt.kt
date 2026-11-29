package com.points.velurebackend.actor.internal.api.extensions

import com.points.velurebackend.actor.internal.api.generated.model.ActorVideoResponse
import com.points.velurebackend.actor.internal.domain.models.ActorVideoDetails

internal fun ActorVideoDetails.toResponse() = ActorVideoResponse(
    id = id,
    title = title,
    rating = rating,
    releaseYear = releaseYear,
    previewUrl = previewUrl,
    filmCoverUrl = filmCoverUrl,
)
