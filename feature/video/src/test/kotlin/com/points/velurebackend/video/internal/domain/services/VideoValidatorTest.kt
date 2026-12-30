package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.core.api.errors.ErrorCodeFactory
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.VideoPurpose
import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoErrorHost
import com.points.velurebackend.video.internal.errors.VideoFieldError
import com.points.velurebackend.video.internal.errors.VideoInvalidPartsException
import com.points.velurebackend.video.internal.errors.VideoValidationException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class VideoValidatorTest {
    private val validator = VideoValidator()
    private val metadata = VideoMetadata("Movie", "", 2026, 0, emptyList(), emptyList(), null, null, null)

    @Test
    fun `upload and metadata errors are collected together`() {
        val invalid = metadata.copy(
            title = " ", description = "a".repeat(5001), releaseYear = 1887, ageRating = -1,
            genres = List(21) { it.toString() }, tags = listOf("t".repeat(51)),
            filmCoverUrl = "https://user@a", teaserVideoId = UUID.randomUUID(), teaserYoutubeUrl = "broken",
        )
        val error = assertFailsWith<VideoValidationException> {
            validator.normalizeMetadata(invalid, VideoPurpose.FILM, UploadFile("", "text/plain", 0))
        }
        assertSame(VideoErrorHost, error.errorHost)
        assertEquals("VIDEO.INVALID_REQUEST", ErrorCodeFactory.create(error.errorHost, error.errorCode))
        assertEquals("Video request validation failed", error.message)
        assertEquals(listOf(
            VideoFieldError("original_name", VideoErrorCode.INVALID_FILE_NAME),
            VideoFieldError("content_type", VideoErrorCode.INVALID_CONTENT_TYPE),
            VideoFieldError("size_bytes", VideoErrorCode.INVALID_FILE_SIZE),
            VideoFieldError("title", VideoErrorCode.INVALID_TITLE),
            VideoFieldError("description", VideoErrorCode.DESCRIPTION_TOO_LONG),
            VideoFieldError("release_year", VideoErrorCode.INVALID_RELEASE_YEAR),
            VideoFieldError("age_rating", VideoErrorCode.INVALID_AGE_RATING),
            VideoFieldError("genres", VideoErrorCode.INVALID_GENRES),
            VideoFieldError("tags", VideoErrorCode.INVALID_TAGS),
            VideoFieldError("film_cover_url", VideoErrorCode.INVALID_COVER_URL),
            VideoFieldError("teaser_video_id", VideoErrorCode.INVALID_TEASER_SOURCE),
            VideoFieldError("teaser_youtube_url", VideoErrorCode.INVALID_TEASER_SOURCE),
            VideoFieldError("teaser_youtube_url", VideoErrorCode.INVALID_YOUTUBE_URL),
        ), error.fieldErrors)
    }

    @Test
    fun `valid boundaries and normalized labels`() {
        val file = UploadFile("a".repeat(255), "video/mp4", 5L shl 40)
        val valid = metadata.copy(
            title = "a".repeat(255), description = "x".repeat(5000), releaseYear = 1888,
            tags = listOf(" abc ", "abc", " "), filmCoverUrl = "https://a.org",
        )
        assertEquals(valid.copy(tags = listOf("abc")), validator.normalizeMetadata(valid, VideoPurpose.FILM, file))
        val error = assertFailsWith<VideoValidationException> {
            validator.normalizeMetadata(metadata, VideoPurpose.FILM, file.copy(sizeBytes = file.sizeBytes + 1))
        }
        assertEquals("Video size is invalid", error.message)
        assertEquals(listOf(VideoFieldError("size_bytes", VideoErrorCode.INVALID_FILE_SIZE)), error.fieldErrors)
    }

    @Test
    fun `teaser cannot itself refer to another teaser`() {
        val error = assertFailsWith<VideoValidationException> {
            validator.normalizeMetadata(metadata.copy(teaserVideoId = UUID.randomUUID()), VideoPurpose.TEASER)
        }
        assertEquals(listOf(VideoFieldError("teaser_video_id", VideoErrorCode.INVALID_TEASER_SOURCE)), error.fieldErrors)
    }

    @Test
    fun `filters identify all fields and deduplicate invalid values`() {
        val long = "x".repeat(256)
        val error = assertFailsWith<VideoValidationException> {
            validator.validateFilters(101, long, long, listOf(long, long), listOf(0, 11), 0, 2025, 2020)
        }
        assertEquals(listOf(
            VideoFieldError("size", VideoErrorCode.INVALID_SIZE),
            VideoFieldError("query", VideoErrorCode.QUERY_TOO_LONG),
            VideoFieldError("genre", VideoErrorCode.GENRE_TOO_LONG),
            VideoFieldError("genres", VideoErrorCode.GENRE_TOO_LONG),
            VideoFieldError("ratings", VideoErrorCode.INVALID_RATING),
            VideoFieldError("min_rating", VideoErrorCode.INVALID_MIN_RATING),
            VideoFieldError("year_from", VideoErrorCode.INVALID_YEAR_RANGE),
            VideoFieldError("year_to", VideoErrorCode.INVALID_YEAR_RANGE),
        ), error.fieldErrors)
    }

    @Test
    fun `invalid single year does not implicate the valid bound`() {
        validator.validateFilters(100, minRating = 10, yearFrom = 1888, yearTo = 2100)
        val error = assertFailsWith<VideoValidationException> { validator.validateFilters(0, yearFrom = 2101, yearTo = 2020) }
        assertEquals(listOf(VideoFieldError("year_from", VideoErrorCode.INVALID_YEAR_RANGE)), error.fieldErrors)
    }

    @Test
    fun `limit and genre name rules`() {
        validator.validateLimit(-1)
        validator.validateLimit(100)
        val error = assertFailsWith<VideoValidationException> { validator.validateLimit(101) }
        assertEquals(listOf(VideoFieldError("limit", VideoErrorCode.INVALID_LIMIT)), error.fieldErrors)
        for (name in listOf(" ", "a".repeat(101))) {
            val invalid = assertFailsWith<VideoValidationException> { validator.normalizeGenreName(name) }
            assertEquals(listOf(VideoFieldError("name", VideoErrorCode.INVALID_GENRE_NAME)), invalid.fieldErrors)
        }
    }

    @Test
    fun `invalid sequence and each blank etag are included`() {
        val error = assertFailsWith<VideoInvalidPartsException> {
            validator.validateCompletedParts(listOf(CompletedUploadPart(2, " "), CompletedUploadPart(2, "")), 2)
        }
        assertEquals(listOf(
            VideoFieldError("parts", VideoErrorCode.INVALID_PARTS),
            VideoFieldError("parts[0].etag", VideoErrorCode.EMPTY_ETAG),
            VideoFieldError("parts[1].etag", VideoErrorCode.EMPTY_ETAG),
        ), error.fieldErrors)
    }
}
