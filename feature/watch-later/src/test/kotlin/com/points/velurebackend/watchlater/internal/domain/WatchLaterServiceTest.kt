package com.points.velurebackend.watchlater.internal.domain

import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.watchlater.internal.data.WatchLaterRepository
import com.points.velurebackend.watchlater.internal.errors.WatchLaterErrorCode
import com.points.velurebackend.watchlater.internal.errors.WatchLaterValidationException
import com.points.velurebackend.watchlater.internal.errors.WatchLaterVideoNotFoundException
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.dao.DataIntegrityViolationException
import java.util.UUID

class WatchLaterServiceTest {

    private val repository: WatchLaterRepository = mock()
    private val videos: VideoCatalog = mock()
    private val service = WatchLaterService(repository, videos, WatchLaterValidator())

    @Test
    fun `add validates video and inserts membership`() {
        whenever(videos.exists(VIDEO_ID)).thenReturn(true)

        service.add(USER_ID, VIDEO_ID)

        verify(repository).add(USER_ID, VIDEO_ID)
    }

    @Test
    fun `add rejects unknown video`() {
        whenever(videos.exists(VIDEO_ID)).thenReturn(false)

        val exception = assertThrows<WatchLaterVideoNotFoundException> { service.add(USER_ID, VIDEO_ID) }

        assertEquals(WatchLaterErrorCode.VIDEO_NOT_FOUND, exception.errorCode)
        verify(repository, never()).add(any(), any())
    }

    @Test
    fun `list applies normalized query and genre and preserves repository order`() {
        val expected = listOf(video(VIDEO_ID), video(SECOND_VIDEO_ID))
        whenever(repository.searchVideoIdsByGenre(USER_ID, "матрица", "фантастика", 20, 7))
            .thenReturn(listOf(VIDEO_ID, SECOND_VIDEO_ID))
        whenever(videos.findByIds(listOf(VIDEO_ID, SECOND_VIDEO_ID))).thenReturn(expected)

        val result = service.getVideos(USER_ID, OffsetPagination.build(20, 7), " Матрица ", " Фантастика ")

        assertEquals(expected, result)
    }

    @Test
    fun `contained video lookup avoids repository call for empty input`() {
        assertEquals(emptySet(), service.findContainedVideoIds(USER_ID, emptyList()))
        verify(repository, never()).findContainedVideoIds(any(), any())
    }

    @Test
    fun `invalid filters fail together before database access`() {
        val error = assertThrows<WatchLaterValidationException> {
            service.getVideos(USER_ID, OffsetPagination.build(20, 0), "q".repeat(256), "g".repeat(101))
        }
        assertEquals(listOf("query", "genre"), error.fieldErrors.map { it.fieldName })
        verifyNoInteractions(repository, videos)
    }

    @Test
    fun `exact offset reaches the repository and empty results skip the catalog`() {
        val pagination = OffsetPagination.build(100, 35)
        assertTrue(service.getVideos(USER_ID, pagination, null, null).isEmpty())
        verify(repository).findVideoIds(USER_ID, 100, 35)
        verifyNoInteractions(videos)
    }

    @Test
    fun `write failure propagates without misclassifying it as a missing video`() {
        whenever(videos.exists(VIDEO_ID)).thenReturn(true)
        val failure = DataIntegrityViolationException("database details")
        whenever(repository.add(USER_ID, VIDEO_ID)).thenThrow(failure)
        assertSame(failure, assertThrows<DataIntegrityViolationException> { service.add(USER_ID, VIDEO_ID) })
    }

    private fun video(id: UUID) = VideoCatalogItem(
        id = id,
        name = "Фильм",
        description = "",
        releaseYear = 2026,
        ageRating = 12,
        genres = emptyList(),
        tags = emptyList(),
        durationSeconds = 120,
        previewUrl = null,
        sizeBytes = 1_024
    )

    private companion object {
        val USER_ID: UUID = UUID.fromString("42ccca34-d25a-443e-b778-3c37f57aec86")
        val VIDEO_ID: UUID = UUID.fromString("838013cd-e942-48f9-904c-d83a97838e68")
        val SECOND_VIDEO_ID: UUID = UUID.fromString("5e4e96f4-ae03-41f5-a90b-903d95593eaf")
    }
}
