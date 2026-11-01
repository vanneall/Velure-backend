package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.internal.domain.errors.VideoErrorCode
import com.points.velurebackend.video.internal.domain.errors.VideoException
import com.points.velurebackend.video.internal.domain.models.Genre
import com.points.velurebackend.video.internal.domain.repositories.GenreRepository
import com.points.velurebackend.core.logging.Loggable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.dao.DataIntegrityViolationException
import java.time.Instant
import java.util.UUID

@Service
internal class GenreService(
    private val repository: GenreRepository
) : Loggable() {

    @Transactional
    fun create(name: String, videoIds: Collection<UUID> = emptyList()): Genre {
        val normalizedName = validateName(name)
        if (repository.findByName(normalizedName) != null) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Genre already exists")
        }
        val now = Instant.now()
        val created = saveUnique(Genre(UUID.randomUUID(), normalizedName, now, now))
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
        val normalizedName = validateName(name)
        val duplicate = repository.findByName(normalizedName)
        if (duplicate != null && duplicate.id != id) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Genre already exists")
        }
        val updated = saveUnique(genre.copy(name = normalizedName, updatedAt = Instant.now()))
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
    fun requireExistingNames(names: List<String>): List<String> = names.map { name ->
        val normalizedName = validateName(name)
        repository.findByName(normalizedName)?.name
            ?: throw VideoException(VideoErrorCode.INVALID_REQUEST, "Genre '$normalizedName' does not exist")
    }.distinct()

    private fun findById(id: UUID): Genre = repository.findById(id)
        ?: throw VideoException(VideoErrorCode.NOT_FOUND, "Genre was not found")

    private fun validateName(name: String): String {
        val normalizedName = name.trim()
        if (normalizedName.isEmpty() || normalizedName.length > MAX_NAME_LENGTH) {
            throw VideoException(VideoErrorCode.INVALID_REQUEST, "Genre name is invalid")
        }
        return normalizedName
    }

    private fun saveUnique(genre: Genre): Genre = try {
        repository.save(genre)
    } catch (_: DataIntegrityViolationException) {
        throw VideoException(VideoErrorCode.INVALID_REQUEST, "Genre already exists")
    }

    private companion object {
        const val MAX_NAME_LENGTH = 100
    }
}
