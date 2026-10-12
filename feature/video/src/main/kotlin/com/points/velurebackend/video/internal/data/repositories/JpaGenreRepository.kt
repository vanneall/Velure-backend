package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.data.entities.GenreEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

internal interface JpaGenreRepository : JpaRepository<GenreEntity, UUID> {

    fun findAllByOrderByNameAsc(): List<GenreEntity>

    fun findByNameIgnoreCase(name: String): GenreEntity?
}
