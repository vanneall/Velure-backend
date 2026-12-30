package com.points.velurebackend.video.internal.domain.models

import java.util.UUID

internal data class FilmSearchResult(
    val id: UUID,
    val title: String,
    val filmCoverUrl: String?,
    val previewKey: String?,
)
