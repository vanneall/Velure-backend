package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.data.entities.GenreEntity
import com.points.velurebackend.video.internal.domain.models.Genre
import com.points.velurebackend.video.internal.domain.errors.VideoErrorCode
import com.points.velurebackend.video.internal.domain.errors.VideoException
import com.points.velurebackend.video.internal.domain.repositories.GenreRepository
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
internal class GenreRepositoryAdapter(
    private val repository: JpaGenreRepository,
    private val videos: JpaVideoRepository
) : GenreRepository {

    override fun save(genre: Genre): Genre = repository.saveAndFlush(genre.toEntity()).toDomain()

    override fun findAll(): List<Genre> = repository.findAllByOrderByNameAsc().map { it.toDomain() }

    override fun findById(id: UUID): Genre? = repository.findById(id).orElse(null)?.toDomain()

    override fun findByName(name: String): Genre? = repository.findByNameIgnoreCase(name)?.toDomain()

    override fun findVideoIds(genreId: UUID): List<UUID> = videos.findVideoIdsByGenreId(genreId)

    override fun replaceVideoIds(genreId: UUID, videoIds: Collection<UUID>) {
        val selectedIds = videoIds.toSet()
        val currentIds = findVideoIds(genreId).toSet()
        val affectedIds = selectedIds + currentIds
        if (affectedIds.isEmpty()) return

        val affectedVideos = videos.findAllById(affectedIds)
        if (!affectedVideos.map { it.id }.containsAll(selectedIds)) {
            throw VideoException(VideoErrorCode.NOT_FOUND, "One or more videos were not found")
        }
        val genre = repository.findById(genreId).orElseThrow {
            VideoException(VideoErrorCode.NOT_FOUND, "Genre was not found")
        }
        affectedVideos.forEach { video ->
            val hasGenre = video.genres.any { it.id == genreId }
            val shouldHaveGenre = video.id in selectedIds
            if (hasGenre == shouldHaveGenre) return@forEach
            if (shouldHaveGenre) video.genres.add(genre)
            else video.genres.removeIf { it.id == genreId }
            video.updatedAt = java.time.Instant.now()
        }
        videos.saveAll(affectedVideos)
    }

    override fun delete(genre: Genre) = repository.deleteById(genre.id)

    private fun Genre.toEntity() = GenreEntity(id, name, createdAt, updatedAt)

    private fun GenreEntity.toDomain() = Genre(id, name, createdAt, updatedAt)
}
