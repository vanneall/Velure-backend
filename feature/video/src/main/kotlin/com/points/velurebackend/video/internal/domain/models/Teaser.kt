package com.points.velurebackend.video.internal.domain.models

import java.util.UUID

internal data class Teaser(
    val filmId: UUID,
    val title: String,
    val teaserVideoId: UUID?,
    val youtubeVideoId: String?
)
