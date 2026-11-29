package com.points.velurebackend.actor.internal.domain.extensions

import com.points.velurebackend.actor.internal.domain.models.ActorVideoDetails
import com.points.velurebackend.video.VideoCatalogItem

internal fun VideoCatalogItem.toActorVideoDetails(rating: Double?) = ActorVideoDetails(
    id = id,
    title = name,
    rating = rating,
    releaseYear = releaseYear,
    previewUrl = previewUrl,
    filmCoverUrl = filmCoverUrl,
)
