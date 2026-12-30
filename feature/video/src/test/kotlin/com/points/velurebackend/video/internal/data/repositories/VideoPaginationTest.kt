package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.core.pagination.OffsetPagination
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class VideoPaginationTest {
    private val repository = mock<JpaVideoRepository>()
    private val adapter = VideoRepositoryAdapter(repository, mock())
    private val pagination = OffsetPagination.build(limit = 20, offset = 35)

    @Test
    fun `catalog and search variants forward exact offsets`() {
        val genres = listOf("drama")
        adapter.findPage(pagination, null, null)
        adapter.findPage(pagination, "film", null)
        adapter.findPage(pagination, null, "drama")
        adapter.findPage(pagination, "film", "drama")
        adapter.findPageByGenres(pagination, null, genres)
        adapter.findPageByGenres(pagination, "film", genres)
        adapter.findPageByRatings(pagination, "film", genres, listOf(8))
        adapter.findPageByRanges(pagination, "film", genres, listOf(8), 7, 1990, 2020)

        verify(repository).findFilms(20, 35)
        verify(repository).searchByOriginalName("film", 20, 35)
        verify(repository).findByGenre("drama", 20, 35)
        verify(repository).searchByOriginalNameAndGenre("film", "drama", 20, 35)
        verify(repository).findByGenres(genres, 20, 35)
        verify(repository).searchByNameAndGenres("film", genres, 20, 35)
        verify(repository).findByRatings("film", genres, true, listOf(8), 20, 35)
        verify(repository).findByRanges("film", genres, true, listOf(8), true, 7, 1990, 2020, 20, 35)
    }

    @Test
    fun `new releases and teasers forward exact offsets`() {
        adapter.findNewestReady(pagination)
        adapter.findRecentTeaserFilms(pagination)

        verify(repository).findNewestReady(20, 35)
        verify(repository).findRecentTeaserFilms(20, 35)
    }
}
