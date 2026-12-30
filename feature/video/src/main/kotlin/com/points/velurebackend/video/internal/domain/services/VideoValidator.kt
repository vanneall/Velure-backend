package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.VideoPurpose
import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoFieldError
import com.points.velurebackend.video.internal.errors.VideoInvalidPartsException
import com.points.velurebackend.video.internal.errors.VideoValidationException
import org.springframework.stereotype.Component
import java.net.URI
import java.util.Locale
import java.util.UUID

internal data class UploadFile(val originalName: String, val contentType: String, val sizeBytes: Long)

internal data class VideoMetadata(
    val title: String,
    val description: String,
    val releaseYear: Int,
    val ageRating: Int,
    val genres: List<String>,
    val tags: List<String>,
    val filmCoverUrl: String?,
    val teaserVideoId: UUID?,
    val teaserYoutubeUrl: String?,
)

@Component
internal class VideoValidator {

    fun normalizeMetadata(input: VideoMetadata, purpose: VideoPurpose, file: UploadFile? = null): VideoMetadata {
        val metadata = input.copy(
            title = input.title.trim(),
            description = input.description.trim(),
            genres = normalizeLabels(input.genres),
            tags = normalizeLabels(input.tags),
            filmCoverUrl = input.filmCoverUrl?.trim()?.takeIf(String::isNotEmpty),
            teaserYoutubeUrl = input.teaserYoutubeUrl?.trim()?.takeIf(String::isNotEmpty),
        )
        val errors = buildList {
            if (file != null) {
                if (file.originalName.isBlank() || file.originalName.length > MAX_NAME_LENGTH) {
                    add(VideoFieldError("original_name", VideoErrorCode.INVALID_FILE_NAME))
                }
                if (file.contentType != "video/mp4") add(VideoFieldError("content_type", VideoErrorCode.INVALID_CONTENT_TYPE))
                if (file.sizeBytes !in 1..MAX_OBJECT_SIZE_BYTES) add(VideoFieldError("size_bytes", VideoErrorCode.INVALID_FILE_SIZE))
            }
            if (metadata.title.length !in 1..MAX_NAME_LENGTH) add(VideoFieldError("title", VideoErrorCode.INVALID_TITLE))
            if (metadata.description.length > 5_000) add(VideoFieldError("description", VideoErrorCode.DESCRIPTION_TOO_LONG))
            if (metadata.releaseYear !in RELEASE_YEARS) add(VideoFieldError("release_year", VideoErrorCode.INVALID_RELEASE_YEAR))
            if (metadata.ageRating < 0) add(VideoFieldError("age_rating", VideoErrorCode.INVALID_AGE_RATING))
            if (invalidLabels(metadata.genres)) add(VideoFieldError("genres", VideoErrorCode.INVALID_GENRES))
            if (invalidLabels(metadata.tags)) add(VideoFieldError("tags", VideoErrorCode.INVALID_TAGS))
            if (metadata.filmCoverUrl != null && httpsUri(metadata.filmCoverUrl) == null) {
                add(VideoFieldError("film_cover_url", VideoErrorCode.INVALID_COVER_URL))
            }
            val hasId = metadata.teaserVideoId != null
            val url = metadata.teaserYoutubeUrl
            if ((hasId && url != null) || purpose == VideoPurpose.TEASER) {
                if (hasId) add(VideoFieldError("teaser_video_id", VideoErrorCode.INVALID_TEASER_SOURCE))
                if (url != null) add(VideoFieldError("teaser_youtube_url", VideoErrorCode.INVALID_TEASER_SOURCE))
            }
            if (url != null && youtubeVideoId(url) == null) {
                add(VideoFieldError("teaser_youtube_url", VideoErrorCode.INVALID_YOUTUBE_URL))
            }
        }
        if (errors.isNotEmpty()) throw VideoValidationException(errors)
        return metadata
    }

    fun validateFilters(
        size: Int,
        query: String? = null,
        genre: String? = null,
        genres: List<String> = emptyList(),
        ratings: List<Int> = emptyList(),
        minRating: Int? = null,
        yearFrom: Int? = null,
        yearTo: Int? = null,
    ) {
        val errors = buildList {
            if (size > MAX_PAGE_SIZE) add(VideoFieldError("size", VideoErrorCode.INVALID_SIZE))
            if (query != null && query.length > MAX_NAME_LENGTH) add(VideoFieldError("query", VideoErrorCode.QUERY_TOO_LONG))
            if (genre != null && genre.length > MAX_GENRE_LENGTH) add(VideoFieldError("genre", VideoErrorCode.GENRE_TOO_LONG))
            if (genres.any { it.length > MAX_GENRE_LENGTH }) add(VideoFieldError("genres", VideoErrorCode.GENRE_TOO_LONG))
            if (ratings.any { it !in 1..10 }) add(VideoFieldError("ratings", VideoErrorCode.INVALID_RATING))
            if (minRating != null && minRating !in 1..10) add(VideoFieldError("min_rating", VideoErrorCode.INVALID_MIN_RATING))
            val reversed = yearFrom != null && yearTo != null && yearFrom > yearTo &&
                yearFrom in RELEASE_YEARS && yearTo in RELEASE_YEARS
            if (yearFrom != null && (yearFrom !in RELEASE_YEARS || reversed)) {
                add(VideoFieldError("year_from", VideoErrorCode.INVALID_YEAR_RANGE))
            }
            if (yearTo != null && (yearTo !in RELEASE_YEARS || reversed)) {
                add(VideoFieldError("year_to", VideoErrorCode.INVALID_YEAR_RANGE))
            }
        }
        if (errors.isNotEmpty()) throw VideoValidationException(errors)
    }

    fun validateLimit(limit: Int) {
        if (limit > MAX_PAGE_SIZE) throw VideoValidationException("limit", VideoErrorCode.INVALID_LIMIT)
    }

    fun normalizeGenreName(name: String): String {
        val normalized = name.trim()
        if (normalized.length !in 1..MAX_GENRE_LENGTH) throw VideoValidationException("name", VideoErrorCode.INVALID_GENRE_NAME)
        return normalized
    }

    fun validatePartNumber(partNumber: Int, maximum: Int) {
        if (partNumber !in 1..maximum) {
            throw VideoInvalidPartsException(
                listOf(VideoFieldError("part_number", VideoErrorCode.INVALID_PART_NUMBER)),
                "Part number must be between 1 and $maximum",
            )
        }
    }

    fun validateCompletedParts(parts: List<CompletedUploadPart>, expectedCount: Int) {
        val errors = buildList {
            if (parts.size != expectedCount || parts.withIndex().any { (index, part) -> part.partNumber != index + 1 }) {
                add(VideoFieldError("parts", VideoErrorCode.INVALID_PARTS))
            }
            parts.forEachIndexed { index, part ->
                if (part.etag.isBlank()) add(VideoFieldError("parts[$index].etag", VideoErrorCode.EMPTY_ETAG))
            }
        }
        if (errors.isNotEmpty()) throw VideoInvalidPartsException(errors, errors.first().errorCode.description)
    }

    private fun normalizeLabels(values: List<String>) = values.map(String::trim).filter(String::isNotEmpty).distinct()

    private fun invalidLabels(labels: List<String>) = labels.size > 20 || labels.any { it.length > 50 }

    private fun httpsUri(url: String): URI? = try {
        URI.create(url).takeIf { it.scheme == "https" && !it.host.isNullOrBlank() && it.userInfo == null }
    } catch (_: IllegalArgumentException) {
        null
    }

    fun youtubeVideoId(url: String): String? {
        val uri = httpsUri(url) ?: return null
        val host = uri.host.lowercase(Locale.ROOT)
        val id = when {
            host == "youtu.be" || host == "www.youtu.be" -> uri.path?.trim('/')
            host == "youtube.com" || host == "www.youtube.com" || host == "m.youtube.com" -> {
                if (uri.path == "/watch") {
                    uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("v=") }?.substringAfter("v=")
                } else {
                    uri.path?.takeIf { it.startsWith("/shorts/") || it.startsWith("/embed/") }?.substringAfterLast('/')
                }
            }
            else -> null
        }
        return id?.takeIf(YOUTUBE_ID::matches)
    }

    private companion object {
        const val MAX_NAME_LENGTH = 255
        const val MAX_GENRE_LENGTH = 100
        const val MAX_PAGE_SIZE = 100
        const val MAX_OBJECT_SIZE_BYTES = 5L * 1024 * 1024 * 1024 * 1024
        val RELEASE_YEARS = 1888..2100
        val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")
    }
}
