package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.data.entities.GenreEntity
import com.points.velurebackend.video.internal.domain.models.Genre
import com.points.velurebackend.video.internal.domain.repositories.GenreRepository
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
internal class GenreRepositoryAdapter(
    private val repository: JpaGenreRepository
) : GenreRepository {

    override fun save(genre: Genre): Genre = repository.saveAndFlush(genre.toEntity()).toDomain()

    override fun findAll(): List<Genre> = repository.findAllByOrderByNameAsc().map { it.toDomain() }

    override fun findById(id: UUID): Genre? = repository.findById(id).orElse(null)?.toDomain()

    override fun findByName(name: String): Genre? = repository.findByNameIgnoreCase(name)?.toDomain()

    override fun delete(genre: Genre) = repository.deleteById(genre.id)

    private fun Genre.toEntity() = GenreEntity(id, name, createdAt, updatedAt)

    private fun GenreEntity.toDomain() = Genre(id, name, createdAt, updatedAt)
}
