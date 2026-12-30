package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.data.entities.VideoEntity
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoPurpose
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoValidationException
import java.util.UUID
import org.springframework.data.domain.PageRequest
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

    override fun findPage(page: Int, size: Int, query: String?, genre: String?): List<Video> {
        val pageable = PageRequest.of(page, size)
        val result = when {
            query != null && genre != null -> repository.searchByOriginalNameAndGenre(query, genre, pageable)
            query != null -> repository.searchByOriginalName(query, pageable)
            genre != null -> repository.findByGenre(genre, pageable)
            else -> repository.findAllByPurposeOrderByCreatedAtDesc(VideoPurpose.FILM, pageable)
        }

        return result
        .content
        .map { it.toDomain() }
    }

    override fun findPageByGenres(page: Int, size: Int, query: String?, genres: List<String>): List<Video> {
        val pageable = PageRequest.of(page, size)
        val result = if (query == null) repository.findByGenres(genres, pageable)
            else repository.searchByNameAndGenres(query, genres, pageable)
        return result.content.map { it.toDomain() }
    }

    override fun findPageByRatings(page: Int, size: Int, query: String?, genres: List<String>, ratings: List<Int>): List<Video> =
        repository.findByRatings(
            query.orEmpty(),
            genres.ifEmpty { listOf("__no_genre_filter__") },
            genres.isNotEmpty(),
            ratings,
            PageRequest.of(page, size)
        ).content.map { it.toDomain() }

    override fun findPageByRanges(page: Int, size: Int, query: String?, genres: List<String>, ratings: List<Int>, minRating: Int?, yearFrom: Int?, yearTo: Int?): List<Video> =
        repository.findByRanges(
            query.orEmpty(),
            genres.ifEmpty { listOf("__no_genre_filter__") },
            genres.isNotEmpty(),
            ratings.ifEmpty { listOf(0) },
            ratings.isNotEmpty(),
            minRating ?: 0,
            yearFrom ?: 1888,
            yearTo ?: 2100,
            PageRequest.of(page, size)
        ).content.map { it.toDomain() }

    override fun findNewestReady(page: Int, size: Int): List<Video> =
        repository.findAllByPurposeAndStatusOrderByCreatedAtDesc(
            VideoPurpose.FILM,
            VideoStatus.READY,
            PageRequest.of(page, size)
        ).content.map { it.toDomain() }

    override fun findRecentTeaserFilms(limit: Int): List<Video> =
        repository.findRecentTeaserFilms(PageRequest.of(0, limit)).map { it.toDomain() }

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
