package com.points.velurebackend.search.internal.domain.models

import java.util.UUID

internal sealed interface SearchItem {

    data class Film(
        val id: UUID,
        val title: String,
        val filmCoverUrl: String?,
        val previewUrl: String?,
    ) : SearchItem

    data class Actor(
        val id: UUID,
        val fullName: String,
        val avatarUrl: String?,
    ) : SearchItem
}
