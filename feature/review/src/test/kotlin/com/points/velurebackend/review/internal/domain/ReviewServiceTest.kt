package com.points.velurebackend.review.internal.domain

import com.points.velurebackend.review.internal.data.ReviewEntity
import com.points.velurebackend.review.internal.data.ReviewAuthorProjection
import com.points.velurebackend.review.internal.data.ReviewRepository
import com.points.velurebackend.video.VideoCatalog
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReviewServiceTest {

    private val repository: ReviewRepository = org.mockito.kotlin.mock()
    private val videos: VideoCatalog = org.mockito.kotlin.mock()
    private val service = ReviewService(repository, videos)

    @Test
    fun `creates first review and trims comment`() {
        whenever(videos.exists(VIDEO_ID)).thenReturn(true)
        whenever(repository.findByUserIdAndVideoId(USER_ID, VIDEO_ID)).thenReturn(null)
        whenever(repository.save(any())).thenAnswer { it.getArgument(0) }

        val result = service.upsert(USER_ID, VIDEO_ID, 5, "  Отличный фильм  ")

        assertEquals(5, result.rating.toInt())
        assertEquals("Отличный фильм", result.comment)
        assertEquals(USER_ID, result.userId)
        assertEquals(VIDEO_ID, result.videoId)
    }

    @Test
    fun `updates existing review instead of creating duplicate`() {
        val createdAt = Instant.parse("2026-10-13T10:00:00Z")
        val existing = ReviewEntity(
            id = REVIEW_ID,
            userId = USER_ID,
            videoId = VIDEO_ID,
            rating = 2,
            comment = "Было скучно",
            createdAt = createdAt,
            updatedAt = createdAt
        )
        whenever(videos.exists(VIDEO_ID)).thenReturn(true)
        whenever(repository.findByUserIdAndVideoId(USER_ID, VIDEO_ID)).thenReturn(existing)
        whenever(repository.save(any())).thenAnswer { it.getArgument(0) }

        val result = service.upsert(USER_ID, VIDEO_ID, 4, "Стало лучше")

        assertEquals(REVIEW_ID, result.id)
        assertEquals(createdAt, result.createdAt)
        assertEquals(4, result.rating.toInt())
        assertEquals("Стало лучше", result.comment)
    }

    @Test
    fun `empty comment is stored as null`() {
        whenever(videos.exists(VIDEO_ID)).thenReturn(true)
        whenever(repository.findByUserIdAndVideoId(USER_ID, VIDEO_ID)).thenReturn(null)
        whenever(repository.save(any())).thenAnswer { it.getArgument(0) }

        val result = service.upsert(USER_ID, VIDEO_ID, 3, "   ")

        assertNull(result.comment)
    }

    @Test
    fun `rejects rating outside one to five`() {
        val exception = assertThrows<ReviewException> {
            service.upsert(USER_ID, VIDEO_ID, 6, null)
        }

        assertEquals(ReviewErrorCode.INVALID_REQUEST, exception.errorCode)
        verify(videos, never()).exists(any())
        verify(repository, never()).save(any())
    }

    @Test
    fun `rejects comment longer than 255 characters`() {
        val exception = assertThrows<ReviewException> {
            service.upsert(USER_ID, VIDEO_ID, 5, "x".repeat(256))
        }

        assertEquals(ReviewErrorCode.INVALID_REQUEST, exception.errorCode)
        verify(videos, never()).exists(any())
    }

    @Test
    fun `rejects review for missing video`() {
        whenever(videos.exists(VIDEO_ID)).thenReturn(false)

        val exception = assertThrows<ReviewException> {
            service.upsert(USER_ID, VIDEO_ID, 5, null)
        }

        assertEquals(ReviewErrorCode.VIDEO_NOT_FOUND, exception.errorCode)
        verify(repository, never()).save(any())
    }

    @Test
    fun `resolves review authors in one lookup`() {
        whenever(repository.findAuthorNames(setOf(USER_ID))).thenReturn(listOf(object : ReviewAuthorProjection {
            override val userId = USER_ID
            override val firstName = "Иван"
            override val lastName = "Петров"
        }))

        assertEquals(mapOf(USER_ID to "Иван Петров"), service.findAuthorNames(setOf(USER_ID)))
        verify(repository).findAuthorNames(setOf(USER_ID))
    }

    @Test
    fun `does not query authors for an empty review page`() {
        assertEquals(emptyMap(), service.findAuthorNames(emptySet()))
        verify(repository, never()).findAuthorNames(any())
    }

    private companion object {
        val USER_ID: UUID = UUID.fromString("42ccca34-d25a-443e-b778-3c37f57aec86")
        val VIDEO_ID: UUID = UUID.fromString("838013cd-e942-48f9-904c-d83a97838e68")
        val REVIEW_ID: UUID = UUID.fromString("79332787-8f87-4d9c-a0d6-03001fbb4f37")
    }
}
