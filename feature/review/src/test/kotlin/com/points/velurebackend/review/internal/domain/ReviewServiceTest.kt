package com.points.velurebackend.review.internal.domain

import com.points.velurebackend.review.internal.data.entities.ReviewEntity
import com.points.velurebackend.review.internal.data.repositories.ReviewAuthorProjection
import com.points.velurebackend.review.internal.data.repositories.ReviewRepository
import com.points.velurebackend.review.internal.domain.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.domain.errors.ReviewException
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import com.points.velurebackend.review.internal.domain.models.ReviewListInput
import com.points.velurebackend.review.internal.domain.services.ReviewService
import com.points.velurebackend.review.internal.domain.services.ReviewValidator
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.core.uuid.UuidGenerator
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull

class ReviewServiceTest {

    private val repository = mockk<ReviewRepository>()
    private val videos = mockk<VideoCatalog>()
    private val service = ReviewService(repository, videos, ReviewValidator(), UuidGenerator())

    @Test
    fun `creates first review and trims comment`() {
        every { videos.exists(VIDEO_ID) } returns true
        every { repository.findByUserIdAndVideoId(USER_ID, VIDEO_ID) } returns null
        every { repository.save(any()) } answers { firstArg() }

        val result = service.upsert(reviewInput(comment = "  Отличный фильм  "))

        assertEquals(5, result.rating)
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
            updatedAt = createdAt,
        )
        every { videos.exists(VIDEO_ID) } returns true
        every { repository.findByUserIdAndVideoId(USER_ID, VIDEO_ID) } returns existing
        every { repository.save(any()) } answers { firstArg() }

        val result = service.upsert(reviewInput(rating = 4, comment = "Стало лучше"))

        assertEquals(REVIEW_ID, result.id)
        assertEquals(createdAt, result.createdAt)
        assertEquals(4, result.rating)
        assertEquals("Стало лучше", result.comment)
    }

    @Test
    fun `empty comment is stored as null`() {
        every { videos.exists(VIDEO_ID) } returns true
        every { repository.findByUserIdAndVideoId(USER_ID, VIDEO_ID) } returns null
        every { repository.save(any()) } answers { firstArg() }

        val result = service.upsert(reviewInput(comment = "   "))

        assertNull(result.comment)
    }

    @Test
    fun `rejects rating outside one to five`() {
        val exception = assertThrows<IllegalArgumentException> {
            service.upsert(reviewInput(rating = 6))
        }

        assertEquals("Rating must be between 1 and 5", exception.message)
        verify(exactly = 0) { videos.exists(any()) }
        verify(exactly = 0) { repository.save(any()) }
    }

    @Test
    fun `rejects comment longer than 255 characters`() {
        val exception = assertThrows<IllegalArgumentException> {
            service.upsert(reviewInput(comment = "x".repeat(256)))
        }

        assertEquals("Comment must not exceed 255 characters", exception.message)
        verify(exactly = 0) { videos.exists(any()) }
    }

    @Test
    fun `rejects review for missing video`() {
        every { videos.exists(VIDEO_ID) } returns false

        val exception = assertThrows<ReviewException> {
            service.upsert(reviewInput())
        }

        assertEquals(ReviewErrorCode.VIDEO_NOT_FOUND, exception.errorCode)
        verify(exactly = 0) { repository.save(any()) }
    }

    @Test
    fun `rejects review list for missing video`() {
        every { videos.exists(VIDEO_ID) } returns false

        val exception = assertThrows<ReviewException> {
            service.getByVideo(
                ReviewListInput(
                    videoId = VIDEO_ID,
                    page = 0,
                    size = 20,
                )
            )
        }

        assertEquals(ReviewErrorCode.VIDEO_NOT_FOUND, exception.errorCode)
        verify(exactly = 0) { repository.findAllByVideoIdOrderByCreatedAtDesc(any(), any()) }
    }

    @Test
    fun `rejects coroutine review list for missing video`() {
        every { videos.exists(VIDEO_ID) } returns false

        val exception = assertThrows<ReviewException> {
            runBlocking {
                service.getByVideoWithAuthors(
                    ReviewListInput(
                        videoId = VIDEO_ID,
                        page = 0,
                        size = 20,
                    )
                )
            }
        }

        assertEquals(ReviewErrorCode.VIDEO_NOT_FOUND, exception.errorCode)
        verify(exactly = 0) { repository.findAllByVideoIdOrderByCreatedAtDesc(any(), any()) }
        verify(exactly = 0) { repository.findAuthorNames(any()) }
    }

    @Test
    fun `resolves author names in database batches`() {
        val userIds = (0..500).map { index -> UUID.nameUUIDFromBytes("user-$index".toByteArray()) }
        every { repository.findAuthorNames(any()) } answers {
            firstArg<List<UUID>>().map { userId ->
                object : ReviewAuthorProjection {
                    override val userId = userId
                    override val firstName = "Иван"
                    override val lastName = "Петров"
                }
            }
        }

        val result = service.findAuthorNames(userIds)

        assertEquals(userIds.size, result.size)
        verify(exactly = 2) { repository.findAuthorNames(any()) }
    }

    @Test
    fun `does not query authors for an empty review page`() {
        assertEquals(emptyMap<UUID, String>(), service.findAuthorNames(emptySet()))
        verify(exactly = 0) { repository.findAuthorNames(any()) }
    }

    private fun reviewInput(
        rating: Int = 5,
        comment: String? = null,
    ) = ReviewInput(
        userId = USER_ID,
        videoId = VIDEO_ID,
        rating = rating,
        comment = comment,
    )

    private companion object {
        val USER_ID: UUID = UUID.fromString("42ccca34-d25a-443e-b778-3c37f57aec86")
        val VIDEO_ID: UUID = UUID.fromString("838013cd-e942-48f9-904c-d83a97838e68")
        val REVIEW_ID: UUID = UUID.fromString("79332787-8f87-4d9c-a0d6-03001fbb4f37")
    }
}
