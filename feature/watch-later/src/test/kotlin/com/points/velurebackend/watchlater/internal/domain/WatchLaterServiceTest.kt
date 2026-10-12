package com.points.velurebackend.watchlater.internal.domain

import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.watchlater.internal.data.WatchLaterRepository
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID
import kotlin.test.assertEquals

class WatchLaterServiceTest {

    private val repository: WatchLaterRepository = mock()
    private val videos: VideoCatalog = mock()
    private val service = WatchLaterService(repository, videos)

    @Test
    fun `add validates video and inserts membership`() {
        whenever(videos.exists(VIDEO_ID)).thenReturn(true)

        service.add(USER_ID, VIDEO_ID)

        verify(repository).add(USER_ID, VIDEO_ID)
    }

    @Test
    fun `add rejects unknown video`() {
        whenever(videos.exists(VIDEO_ID)).thenReturn(false)

        val exception = assertThrows<WatchLaterException> { service.add(USER_ID, VIDEO_ID) }

        assertEquals(WatchLaterErrorCode.VIDEO_NOT_FOUND, exception.errorCode)
        verify(repository, never()).add(any(), any())
    }

    @Test
    fun `list applies normalized query and genre and preserves repository order`() {
        val expected = listOf(video(VIDEO_ID), video(SECOND_VIDEO_ID))
        whenever(repository.searchVideoIdsByGenre(eq(USER_ID), eq("матрица"), eq("фантастика"), any()))
            .thenReturn(listOf(VIDEO_ID, SECOND_VIDEO_ID))
        whenever(videos.findByIds(listOf(VIDEO_ID, SECOND_VIDEO_ID))).thenReturn(expected)

        val result = service.getVideos(USER_ID, 0, 20, " Матрица ", " Фантастика ")

        assertEquals(expected, result)
    }

    @Test
    fun `contained video lookup avoids repository call for empty input`() {
        assertEquals(emptySet(), service.findContainedVideoIds(USER_ID, emptyList()))
        verify(repository, never()).findContainedVideoIds(any(), any())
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
