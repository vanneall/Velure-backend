package com.points.velurebackend.watchhistory.internal.domain

import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.watchhistory.internal.data.WatchHistoryEntity
import com.points.velurebackend.watchhistory.internal.data.WatchHistoryId
import com.points.velurebackend.watchhistory.internal.data.WatchHistoryRepository
import org.junit.jupiter.api.Test
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.never
import org.mockito.kotlin.whenever
import org.springframework.data.domain.SliceImpl
import java.time.Instant
import java.util.Optional
import java.util.UUID
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals

class WatchHistoryServiceTest {

    private val repository: WatchHistoryRepository = mock()
    private val videos: VideoCatalog = mock()
    private val service = WatchHistoryService(repository, videos)

    @Test
    fun `98 percent marks video as completed`() {
        prepareVideo(durationSeconds = 100, savedPosition = 98, completed = true)

        val result = service.update(USER_ID, VIDEO_ID, 98)

        assertTrue(result.completed)
        verify(repository).upsert(USER_ID, VIDEO_ID, 98, true)
    }

    @Test
    fun `position below 98 percent remains unfinished`() {
        prepareVideo(durationSeconds = 100, savedPosition = 97, completed = false)

        val result = service.update(USER_ID, VIDEO_ID, 97)

        assertFalse(result.completed)
        verify(repository).upsert(USER_ID, VIDEO_ID, 97, false)
    }

    @Test
    fun `position is clamped to video duration`() {
        prepareVideo(durationSeconds = 100, savedPosition = 100, completed = true)

        service.update(USER_ID, VIDEO_ID, 150)

        verify(repository).upsert(USER_ID, VIDEO_ID, 100, true)
    }

    @Test
    fun `zero position does not overwrite existing progress`() {
        val existing = WatchHistoryEntity(
            id = WatchHistoryId(USER_ID, VIDEO_ID),
            positionSeconds = 240,
            completed = false,
            updatedAt = Instant.now()
        )
        whenever(repository.findById(WatchHistoryId(USER_ID, VIDEO_ID))).thenReturn(Optional.of(existing))

        val result = service.update(USER_ID, VIDEO_ID, 0)

        kotlin.test.assertEquals(240, result.positionSeconds)
        verify(repository, never()).upsert(eq(USER_ID), eq(VIDEO_ID), eq(0L), eq(false))
    }

    @Test
    fun `continue videos preserve recent viewing order`() {
        val olderVideoId = UUID.randomUUID()
        val videoIds = listOf(VIDEO_ID, olderVideoId)
        whenever(repository.findContinueVideoIds(eq(USER_ID), org.mockito.kotlin.any())).thenReturn(SliceImpl(videoIds))
        whenever(repository.findProgress(USER_ID, videoIds)).thenReturn(videoIds.mapIndexed { index, videoId ->
            WatchHistoryEntity(
                id = WatchHistoryId(USER_ID, videoId),
                positionSeconds = (index + 1).toLong(),
                completed = false
            )
        })
        whenever(videos.findByIds(videoIds)).thenReturn(videoIds.reversed().map { videoId ->
            VideoCatalogItem(
                id = videoId,
                name = "Фильм",
                description = "",
                releaseYear = 2026,
                ageRating = 0,
                genres = emptyList(),
                tags = emptyList(),
                durationSeconds = 100,
                previewUrl = null,
                sizeBytes = 1_024
            )
        })

        val result = service.getContinueVideos(USER_ID, 20, 0)

        assertEquals(videoIds, result.map { it.video.id })
        assertEquals(listOf(1L, 2L), result.map { it.progress.positionSeconds })
    }

    private fun prepareVideo(durationSeconds: Long, savedPosition: Long, completed: Boolean) {
        whenever(videos.findByIds(listOf(VIDEO_ID))).thenReturn(
            listOf(
                VideoCatalogItem(
                    id = VIDEO_ID,
                    name = "Фильм",
                    description = "",
                    releaseYear = 2026,
                    ageRating = 0,
                    genres = emptyList(),
                    tags = emptyList(),
                    durationSeconds = durationSeconds,
                    previewUrl = null,
                    sizeBytes = 1_024
                )
            )
        )
        whenever(repository.findById(eq(WatchHistoryId(USER_ID, VIDEO_ID)))).thenReturn(
            Optional.of(
                WatchHistoryEntity(
                    id = WatchHistoryId(USER_ID, VIDEO_ID),
                    positionSeconds = savedPosition,
                    completed = completed,
                    updatedAt = Instant.now(),
                    completedAt = Instant.now().takeIf { completed }
                )
            )
        )
    }

    private companion object {
        val USER_ID: UUID = UUID.fromString("42ccca34-d25a-443e-b778-3c37f57aec86")
        val VIDEO_ID: UUID = UUID.fromString("838013cd-e942-48f9-904c-d83a97838e68")
    }
}
