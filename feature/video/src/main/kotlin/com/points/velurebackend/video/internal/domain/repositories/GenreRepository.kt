package com.points.velurebackend.video.internal.domain.repositories

import com.points.velurebackend.video.internal.domain.models.Genre
import java.util.UUID

internal interface GenreRepository {

    fun save(genre: Genre): Genre

    fun findAll(): List<Genre>

    fun findById(id: UUID): Genre?

    fun findByName(name: String): Genre?

    fun findVideoIds(genreId: UUID): List<UUID>

    fun replaceVideoIds(genreId: UUID, videoIds: Collection<UUID>)

    fun delete(genre: Genre)
}
