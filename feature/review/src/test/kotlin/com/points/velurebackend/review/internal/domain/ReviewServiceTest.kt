package com.points.velurebackend.review.internal.domain

import com.points.velurebackend.review.internal.ReviewTestHelper.review
import com.points.velurebackend.review.internal.ReviewTestHelper.userId
import com.points.velurebackend.review.internal.ReviewTestHelper.videoId
import com.points.velurebackend.review.internal.data.repositories.ReviewDatasource
import com.points.velurebackend.review.internal.domain.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.domain.errors.ReviewException
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import com.points.velurebackend.review.internal.domain.models.ReviewListInput
import com.points.velurebackend.review.internal.domain.services.ReviewService
import com.points.velurebackend.review.internal.domain.services.ReviewValidator
import com.points.velurebackend.video.VideoCatalog
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ReviewServiceTest {

    private val datasource = mockk<ReviewDatasource>()
    private val videos = mockk<VideoCatalog>()
    private val service = ReviewService(datasource, videos, ReviewValidator())

    init {
        every { datasource.findAuthorName(any()) } returns null
    }

    @Test
    fun `creates review with normalized comment`() {
        every { videos.exists(videoId) } returns true
        val normalizedInput = slot<ReviewInput>()
        every { datasource.upsert(capture(normalizedInput)) } answers {
            val input = normalizedInput.captured
            review().copy(
                userId = input.userId,
                videoId = input.videoId,
                rating = input.rating,
                comment = input.comment,
            )
        }

        val result = service.upsertWithAuthor(reviewInput(comment = "  Отличный фильм  "))

        assertEquals(5, result.rating)
        assertEquals("Отличный фильм", result.comment)
        assertEquals(userId, result.userId)
        assertEquals(videoId, result.videoId)
        assertEquals("Отличный фильм", normalizedInput.captured.comment)
    }

    @Test
    fun `empty comment is normalized to null`() {
        every { videos.exists(videoId) } returns true
        val normalizedInput = slot<ReviewInput>()
        every { datasource.upsert(capture(normalizedInput)) } returns review().copy(comment = null)

        val result = service.upsertWithAuthor(reviewInput(comment = "   "))

        assertNull(result.comment)
        assertNull(normalizedInput.captured.comment)
    }

    @Test
    fun `rejects rating outside one to ten`() {
        val exception = assertThrows<IllegalArgumentException> {
            service.upsertWithAuthor(reviewInput(rating = 11))
        }

        assertEquals("Rating must be between 1 and 10", exception.message)
        verify(exactly = 0) { videos.exists(any()) }
        verify(exactly = 0) { datasource.upsert(any()) }
    }

    @Test
    fun `rejects comment longer than 255 characters`() {
        val exception = assertThrows<IllegalArgumentException> {
            service.upsertWithAuthor(reviewInput(comment = "x".repeat(256)))
        }

        assertEquals("Comment must not exceed 255 characters", exception.message)
        verify(exactly = 0) { videos.exists(any()) }
        verify(exactly = 0) { datasource.upsert(any()) }
    }

    @Test
    fun `rejects review for missing video`() {
        every { videos.exists(videoId) } returns false

        val exception = assertThrows<ReviewException> {
            service.upsertWithAuthor(reviewInput())
        }

        assertEquals(ReviewErrorCode.VIDEO_NOT_FOUND, exception.errorCode)
        verify(exactly = 0) { datasource.upsert(any()) }
        verify(exactly = 0) { datasource.findAuthorName(any()) }
    }

    @Test
    fun `rejects review list for missing video before loading reviews or authors`() {
        every { videos.exists(videoId) } returns false

        val exception = assertThrows<ReviewException> {
            service.getReviews(reviewListInput())
        }

        assertEquals(ReviewErrorCode.VIDEO_NOT_FOUND, exception.errorCode)
        verify(exactly = 0) { datasource.getReviewsByVideo(any()) }
        verify(exactly = 0) { datasource.findAuthorName(any()) }
    }

    private fun reviewInput(
        rating: Int = 5,
        comment: String? = null,
    ) = ReviewInput(
        userId = userId,
        videoId = videoId,
        rating = rating,
        comment = comment,
    )

    private fun reviewListInput() = ReviewListInput(
        videoId = videoId,
        page = 0,
        size = 20,
    )
}
