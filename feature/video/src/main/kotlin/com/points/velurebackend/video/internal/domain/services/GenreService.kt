package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.video.internal.domain.models.Genre
import com.points.velurebackend.video.internal.domain.repositories.GenreRepository
import com.points.velurebackend.video.internal.errors.GenreNotFoundException
import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoValidationException
import java.time.Instant
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
internal class GenreService(
    private val repository: GenreRepository,
    private val validator: VideoValidator,
) : Loggable() {

    @Transactional
    fun create(name: String, videoIds: Collection<UUID> = emptyList()): Genre {
        val normalizedName = validator.normalizeGenreName(name)
        if (repository.findByName(normalizedName) != null) {
            throw VideoValidationException("name", VideoErrorCode.GENRE_ALREADY_EXISTS)
        }
        val now = Instant.now()
        val created = repository.save(Genre(UUID.randomUUID(), normalizedName, now, now))
        repository.replaceVideoIds(created.id, videoIds)
        logger.info { "Genre created: genre_id=${created.id}, videos_count=${videoIds.size}" }
        return created
    }

    @Transactional(readOnly = true)
    fun getAll(): List<Genre> = repository.findAll().also {
        logger.debug { "Genres listed: result_count=${it.size}" }
    }

    @Transactional(readOnly = true)
    fun findVideoIds(genreId: UUID): List<UUID> = repository.findVideoIds(genreId)

    @Transactional
    fun update(id: UUID, name: String, videoIds: Collection<UUID>? = null): Genre {
        val genre = findById(id)
        val normalizedName = validator.normalizeGenreName(name)
        val duplicate = repository.findByName(normalizedName)
        if (duplicate != null && duplicate.id != id) {
            throw VideoValidationException("name", VideoErrorCode.GENRE_ALREADY_EXISTS)
        }
        val updated = repository.save(genre.copy(name = normalizedName, updatedAt = Instant.now()))
        if (videoIds != null) repository.replaceVideoIds(id, videoIds)
        logger.info { "Genre updated: genre_id=$id, videos_count=${videoIds?.size ?: 0}" }
        return updated
    }

    @Transactional
    fun delete(id: UUID) {
        repository.delete(findById(id))
        logger.info { "Genre deleted: genre_id=$id" }
    }

    @Transactional(readOnly = true)
    fun findName(name: String): String? = repository.findByName(name)?.name

    private fun findById(id: UUID): Genre = repository.findById(id) ?: throw GenreNotFoundException()
}
