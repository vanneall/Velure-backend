package com.points.velurebackend.review.internal.domain

import com.points.velurebackend.core.api.errors.InvalidInputException
import com.points.velurebackend.review.internal.ReviewTestHelper.review
import com.points.velurebackend.review.internal.ReviewTestHelper.userId
import com.points.velurebackend.review.internal.ReviewTestHelper.videoId
import com.points.velurebackend.review.internal.data.repositories.ReviewDatasource
import com.points.velurebackend.review.internal.assertReviewError
import com.points.velurebackend.review.internal.errors.ReviewAlreadyExistsException
import com.points.velurebackend.review.internal.errors.ReviewErrorCode
import com.points.velurebackend.review.internal.errors.ReviewValidationException
import com.points.velurebackend.review.internal.errors.ReviewVideoNotFoundException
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
import kotlin.test.assertIs
import kotlin.test.assertSame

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
        val exception = assertReviewError<ReviewValidationException>(ReviewErrorCode.INVALID_RATING) {
            service.upsertWithAuthor(reviewInput(rating = 11))
        }

        assertEquals("Rating must be between 1 and 10", exception.message)
        verify(exactly = 0) { videos.exists(any()) }
        verify(exactly = 0) { datasource.upsert(any()) }
    }

    @Test
    fun `rejects comment longer than 255 characters`() {
        val exception = assertReviewError<ReviewValidationException>(ReviewErrorCode.COMMENT_TOO_LONG) {
            service.upsertWithAuthor(reviewInput(comment = "x".repeat(256)))
        }

        assertEquals("Comment must not exceed 255 characters", exception.message)
        verify(exactly = 0) { videos.exists(any()) }
        verify(exactly = 0) { datasource.upsert(any()) }
    }

    @Test
    fun `rejects review for missing video`() {
        every { videos.exists(videoId) } returns false

        assertReviewError<ReviewVideoNotFoundException>(ReviewErrorCode.VIDEO_NOT_FOUND) {
            service.upsertWithAuthor(reviewInput())
        }

        verify(exactly = 0) { datasource.upsert(any()) }
        verify(exactly = 0) { datasource.findAuthorName(any()) }
    }

    @Test
    fun `rejects review list for missing video before loading reviews or authors`() {
        every { videos.exists(videoId) } returns false

        assertReviewError<ReviewVideoNotFoundException>(ReviewErrorCode.VIDEO_NOT_FOUND) {
            service.getReviews(reviewListInput())
        }

        verify(exactly = 0) { datasource.getReviewsByVideo(any()) }
        verify(exactly = 0) { datasource.findAuthorName(any()) }
    }

    @Test
    fun `missing video stops rating distribution lookup`() {
        every { videos.exists(videoId) } returns false

        assertReviewError<ReviewVideoNotFoundException>(ReviewErrorCode.VIDEO_NOT_FOUND) {
            service.getRatingDistribution(videoId)
        }
        verify(exactly = 0) { datasource.getRatingCounts(any()) }
    }

    @Test
    fun `invalid review returns both violations before video lookup`() {
        val error = assertReviewError<ReviewValidationException>(ReviewErrorCode.VALIDATION_FAILED) {
            service.upsertWithAuthor(reviewInput(rating = 0, comment = "x".repeat(256)))
        }
        assertEquals(listOf("rating", "comment"), error.fieldErrors.map { it.fieldName })
        verify(exactly = 0) { videos.exists(any()) }
        verify(exactly = 0) { datasource.upsert(any()) }
    }

    @Test
    fun `oversized page stops review list lookup`() {
        val error = assertReviewError<ReviewValidationException>(ReviewErrorCode.INVALID_PAGE_SIZE) {
            service.getReviews(reviewListInput().copy(size = 101))
        }
        assertEquals("size", error.fieldErrors.single().fieldName)
        verify(exactly = 0) { videos.exists(any()) }
        verify(exactly = 0) { datasource.getReviewsByVideo(any()) }
    }

    @Test
    fun `user review registry preserves common validation error`() {
        val error = assertThrows<InvalidInputException> { service.getUserReviewDetails(userId, 0, 101) }
        assertEquals(ReviewErrorCode.INVALID_PAGE_SIZE, assertIs<ReviewValidationException>(error.cause).errorCode)
        verify(exactly = 0) { datasource.getUserReviewRecords(any(), any(), any()) }
    }

    @Test
    fun `user ratings registry preserves common validation error`() {
        val error = assertThrows<InvalidInputException> { service.getUserRatings(userId, 0, 101) }
        assertEquals(ReviewErrorCode.INVALID_PAGE_SIZE, assertIs<ReviewValidationException>(error.cause).errorCode)
        verify(exactly = 0) { datasource.getUserReviewRecords(any(), any(), any()) }
    }

    @Test
    fun `insert errors propagate without looking up author`() {
        every { videos.exists(videoId) } returns true
        for (error in listOf(ReviewAlreadyExistsException(), IllegalStateException("database failure"))) {
            every { datasource.upsert(any()) } throws error
            assertSame(error, assertThrows<RuntimeException> { service.upsertWithAuthor(reviewInput()) })
        }
        verify(exactly = 0) { datasource.findAuthorName(any()) }
    }

    @Test
    fun `deleting an absent review remains idempotent`() {
        every { datasource.remove(userId, videoId) } returns 0

        service.remove(userId, videoId)

        verify { datasource.remove(userId, videoId) }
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
