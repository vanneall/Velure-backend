package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.video.internal.data.entities.VideoEntity
import com.points.velurebackend.video.internal.domain.models.FilmSearchResult
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoValidationException
import java.util.UUID
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
@Transactional(readOnly = true)
internal class VideoRepositoryAdapter(
    private val repository: JpaVideoRepository,
    private val genreRepository: JpaGenreRepository
) : VideoRepository {

    @Transactional
    override fun save(video: Video): Video = repository.save(video.toEntity()).toDomain()

    override fun findById(id: UUID): Video? = repository.findById(id).orElse(null)?.toDomain()

    override fun existsById(id: UUID): Boolean = repository.existsById(id)

    override fun findAllByIds(ids: Collection<UUID>): List<Video> =
        repository.findAllById(ids).map { it.toDomain() }

    override fun findExistingIds(ids: Collection<UUID>): Set<UUID> =
        if (ids.isEmpty()) emptySet() else repository.findExistingIds(ids)

    override fun findReadyFilmsByTitle(query: String, limit: Int): List<FilmSearchResult> =
        repository.findReadyFilmsByTitle(query, limit)

    override fun findPage(pagination: OffsetPagination, query: String?, genre: String?): List<Video> {
        val (limit, offset) = pagination
        val result = when {
            query != null && genre != null -> repository.searchByOriginalNameAndGenre(query, genre, limit, offset)
            query != null -> repository.searchByOriginalName(query, limit, offset)
            genre != null -> repository.findByGenre(genre, limit, offset)
            else -> repository.findFilms(limit, offset)
        }

        return result.map { it.toDomain() }
    }

    override fun findPageByGenres(pagination: OffsetPagination, query: String?, genres: List<String>): List<Video> {
        val (limit, offset) = pagination
        val result = if (query == null) repository.findByGenres(genres, limit, offset)
            else repository.searchByNameAndGenres(query, genres, limit, offset)
        return result.map { it.toDomain() }
    }

    override fun findPageByRatings(pagination: OffsetPagination, query: String?, genres: List<String>, ratings: List<Int>): List<Video> =
        repository.findByRatings(
            query.orEmpty(),
            genres.ifEmpty { listOf("__no_genre_filter__") },
            genres.isNotEmpty(),
            ratings,
            pagination.limit,
            pagination.offset,
        ).map { it.toDomain() }

    override fun findPageByRanges(
        pagination: OffsetPagination,
        query: String?,
        genres: List<String>,
        ratings: List<Int>,
        minRating: Int?,
        yearFrom: Int?,
        yearTo: Int?,
    ): List<Video> =
        repository.findByRanges(
            query.orEmpty(),
            genres.ifEmpty { listOf("__no_genre_filter__") },
            genres.isNotEmpty(),
            ratings.ifEmpty { listOf(0) },
            ratings.isNotEmpty(),
            minRating ?: 0,
            yearFrom ?: 1888,
            yearTo ?: 2100,
            pagination.limit,
            pagination.offset,
        ).map { it.toDomain() }

    override fun findNewestReady(pagination: OffsetPagination): List<Video> =
        repository.findNewestReady(pagination.limit, pagination.offset).map { it.toDomain() }

    override fun findRecentTeaserFilms(pagination: OffsetPagination): List<Video> =
        repository.findRecentTeaserFilms(pagination.limit, pagination.offset).map { it.toDomain() }

    override fun findByStatus(status: VideoStatus): List<Video> =
        repository.findAllByStatus(status).map { it.toDomain() }

    @Transactional
    override fun delete(video: Video) {
        repository.deleteById(video.id)
    }

    private fun Video.toEntity() = VideoEntity(
        id = id,
        objectKey = objectKey,
        s3UploadId = s3UploadId,
        originalName = originalName,
        title = title,
        description = description,
        releaseYear = releaseYear,
        ageRating = ageRating,
        genres = genres.map { genreName ->
            genreRepository.findByNameIgnoreCase(genreName)
                ?: throw VideoValidationException("genres", VideoErrorCode.UNKNOWN_GENRE)
        }.toMutableSet(),
        tags = tags,
        contentType = contentType,
        sizeBytes = sizeBytes,
        durationSeconds = durationSeconds,
        previewObjectKey = previewObjectKey,
        filmCoverUrl = filmCoverUrl,
        purpose = purpose,
        teaserVideoId = teaserVideoId,
        teaserYoutubeUrl = teaserYoutubeUrl,
        previewStatus = previewStatus,
        hlsManifestObjectKey = hlsManifestObjectKey,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun VideoEntity.toDomain() = Video(
        id = id,
        objectKey = objectKey,
        s3UploadId = s3UploadId,
        originalName = originalName,
        title = title,
        description = description,
        releaseYear = releaseYear,
        ageRating = ageRating,
        genres = genres.map { it.name }.sorted(),
        tags = tags,
        contentType = contentType,
        sizeBytes = sizeBytes,
        durationSeconds = durationSeconds,
        previewObjectKey = previewObjectKey,
        filmCoverUrl = filmCoverUrl,
        purpose = purpose,
        teaserVideoId = teaserVideoId,
        teaserYoutubeUrl = teaserYoutubeUrl,
        previewStatus = previewStatus,
        hlsManifestObjectKey = hlsManifestObjectKey,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
