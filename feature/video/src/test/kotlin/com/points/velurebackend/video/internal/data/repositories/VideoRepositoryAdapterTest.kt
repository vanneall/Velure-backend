package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoFieldError
import com.points.velurebackend.video.internal.errors.VideoValidationException
import com.points.velurebackend.video.internal.uploadingVideo
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VideoRepositoryAdapterTest {
    @Test
    fun `genre removed before save prevents a write`() {
        val videos = mock<JpaVideoRepository>()
        val adapter = VideoRepositoryAdapter(videos, mock())
        val video = uploadingVideo(UUID.randomUUID()).copy(genres = listOf("Drama"))
        val error = assertFailsWith<VideoValidationException> { adapter.save(video) }
        assertEquals(listOf(VideoFieldError("genres", VideoErrorCode.UNKNOWN_GENRE)), error.fieldErrors)
        verifyNoInteractions(videos)
    }
}
