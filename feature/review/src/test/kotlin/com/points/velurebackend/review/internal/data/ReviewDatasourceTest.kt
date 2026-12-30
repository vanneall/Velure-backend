package com.points.velurebackend.review.internal.data

import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.core.uuid.UuidGenerator
import com.points.velurebackend.review.internal.ReviewTestHelper.reviewId
import com.points.velurebackend.review.internal.ReviewTestHelper.userId
import com.points.velurebackend.review.internal.ReviewTestHelper.videoId
import com.points.velurebackend.review.internal.assertReviewError
import com.points.velurebackend.review.internal.data.entities.ReviewEntity
import com.points.velurebackend.review.internal.data.repositories.ReviewDatasource
import com.points.velurebackend.review.internal.data.repositories.ReviewRepository
import com.points.velurebackend.review.internal.domain.models.ReviewInput
import com.points.velurebackend.review.internal.domain.models.ReviewListInput
import com.points.velurebackend.review.internal.errors.ReviewAlreadyExistsException
import com.points.velurebackend.review.internal.errors.ReviewErrorCode
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.dao.DataAccessResourceFailureException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class ReviewDatasourceTest {
    private val repository = mockk<ReviewRepository>()
    private val ids = mockk<UuidGenerator>()
    private val datasource = ReviewDatasource(repository, ids)
    private val input = ReviewInput(userId, videoId, rating = 7, comment = null)

    @Test
    fun `review queries forward exact offsets and normalized limits`() {
        val pagination = OffsetPagination.build(limit = 150, offset = 35)
        every { repository.findReviewDetailsByVideoId(videoId, "NEWEST", 100, 35) } returns emptyList()
        every { repository.findUserReviewRecords(userId, 100, 35) } returns emptyList()

        datasource.getReviewsByVideo(ReviewListInput(videoId, pagination))
        datasource.getUserReviewRecords(userId, pagination)

        verify { repository.findReviewDetailsByVideoId(videoId, "NEWEST", 100, 35) }
        verify { repository.findUserReviewRecords(userId, 100, 35) }
    }

    @Test
    fun `new review is returned after insertion`() {
        prepareInsert()
        every { repository.insertIfAbsent(reviewId, userId, videoId, 7, "text", any()) } returns 1

        val review = datasource.upsert(input.copy(comment = "text"))

        assertEquals(reviewId, review.id)
        assertEquals("text", review.comment)
        assertEquals(input.rating, review.rating)
    }

    @Test
    fun `concurrent insert reports review conflict`() {
        prepareInsert()
        every { repository.insertIfAbsent(reviewId, userId, videoId, 7, null, any()) } returns 0

        assertReviewError<ReviewAlreadyExistsException>(ReviewErrorCode.ALREADY_EXISTS) {
            datasource.upsert(input)
        }
    }

    @Test
    fun `insert failure reaches the application handler unchanged`() {
        prepareInsert()
        val failure = DataAccessResourceFailureException("database details")
        every { repository.insertIfAbsent(reviewId, userId, videoId, 7, null, any()) } throws failure

        assertSame(failure, assertFailsWith<DataAccessResourceFailureException> { datasource.upsert(input) })
    }

    @Test
    fun `updating an existing review does not attempt another insert`() {
        val existing = ReviewEntity(id = reviewId, userId = userId, videoId = videoId)
        every { repository.findByUserIdAndVideoId(userId, videoId) } returns existing
        val updated = datasource.upsert(input)

        assertEquals(reviewId, updated.id)
        assertEquals(input.rating, updated.rating)
        verify(exactly = 0) { repository.insertIfAbsent(any(), any(), any(), any(), any(), any()) }
    }

    private fun prepareInsert() {
        every { repository.findByUserIdAndVideoId(userId, videoId) } returns null
        every { ids.generate() } returns reviewId
    }
}
