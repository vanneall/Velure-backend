package com.points.velurebackend.search.internal.api.extensions

import com.points.velurebackend.search.internal.api.generated.model.SearchItemResponse
import com.points.velurebackend.search.internal.domain.models.SearchItem

internal fun SearchItem.toResponse(): SearchItemResponse = when (this) {
    is SearchItem.Film -> SearchItemResponse(
        id = id,
        type = SearchItemResponse.Type.film,
        text = title,
        previewUrl = previewUrl,
        filmCoverUrl = filmCoverUrl,
    )
    is SearchItem.Actor -> SearchItemResponse(
        id = id,
        type = SearchItemResponse.Type.actor,
        text = fullName,
        avatarUrl = avatarUrl,
    )
}
