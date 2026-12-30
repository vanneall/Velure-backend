package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.errors.GenreNotFoundException
import com.points.velurebackend.video.internal.errors.VideoNotFoundException
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GenreRepositoryAdapterTest {
    private val genres = mock<JpaGenreRepository>()
    private val videos = mock<JpaVideoRepository>()
    private val adapter = GenreRepositoryAdapter(genres, videos)
    private val genreId = UUID.randomUUID()

    @Test
    fun `reports all missing video IDs only once`() {
        val a = UUID.randomUUID()
        val b = UUID.randomUUID()
        val error = assertFailsWith<VideoNotFoundException> { adapter.replaceVideoIds(genreId, listOf(a, b, a)) }
        assertEquals("Videos were not found: $a, $b", error.message)
        verifyNoInteractions(genres)
    }

    @Test
    fun `genre removed before changing associations`() {
        whenever(videos.findVideoIdsByGenreId(genreId)).thenReturn(listOf(UUID.randomUUID()))
        assertFailsWith<GenreNotFoundException> { adapter.replaceVideoIds(genreId, emptyList()) }
    }
}
