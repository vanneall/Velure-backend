package com.points.velurebackend.search.internal.domain.extensions

import com.points.velurebackend.core.api.actor.ActorSummary
import com.points.velurebackend.search.internal.domain.models.SearchItem
import com.points.velurebackend.video.FilmMatch

internal fun FilmMatch.toSearchItem(): SearchItem.Film =
    SearchItem.Film(
        id = id,
        title = title,
        filmCoverUrl = filmCoverUrl,
        previewUrl = previewUrl?.toString(),
    )

internal fun ActorSummary.toSearchItem(): SearchItem.Actor =
    SearchItem.Actor(id, fullName, avatarUrl)
