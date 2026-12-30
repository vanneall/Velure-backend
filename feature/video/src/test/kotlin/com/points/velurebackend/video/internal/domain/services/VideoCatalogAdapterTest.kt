package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.FilmMatch
import com.points.velurebackend.video.internal.domain.models.FilmSearchResult
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import java.net.URI
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals

class VideoCatalogAdapterTest {
    @Test
    fun `film search signs only available previews and preserves result order`() {
        val videos = mock<VideoService>()
        val repository = mock<VideoRepository>()
        val catalog = VideoCatalogAdapter(videos, repository)
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        val url = URI.create("https://example.org/preview")
        whenever(repository.findReadyFilmsByTitle("мир", 6)).thenReturn(
            listOf(
                FilmSearchResult(first, "Мир", "cover", "key"),
                FilmSearchResult(second, "Мир 2", null, null),
            )
        )
        whenever(videos.createPreviewUrl("key")).thenReturn(PresignedUrl(url, Instant.MAX))

        assertEquals(
            listOf(FilmMatch(first, "Мир", "cover", url), FilmMatch(second, "Мир 2", null, null)),
            catalog.findFilms("мир", 6),
        )
        verify(videos).createPreviewUrl("key")
        verifyNoMoreInteractions(videos)
    }
}
