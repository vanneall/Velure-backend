package com.points.velurebackend.video.internal.domain.repositories

import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.video.internal.domain.models.FilmSearchResult
import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import java.util.UUID

internal interface VideoRepository {

    fun save(video: Video): Video

    fun findById(id: UUID): Video?

    fun existsById(id: UUID): Boolean

    fun findAllByIds(ids: Collection<UUID>): List<Video>

    fun findExistingIds(ids: Collection<UUID>): Set<UUID>

    fun findReadyFilmsByTitle(query: String, limit: Int): List<FilmSearchResult>

    fun findPage(pagination: OffsetPagination, query: String?, genre: String?): List<Video>

    fun findPageByGenres(pagination: OffsetPagination, query: String?, genres: List<String>): List<Video>

    fun findPageByRatings(pagination: OffsetPagination, query: String?, genres: List<String>, ratings: List<Int>): List<Video>

    fun findPageByRanges(
        pagination: OffsetPagination,
        query: String?,
        genres: List<String>,
        ratings: List<Int>,
        minRating: Int?,
        yearFrom: Int?,
        yearTo: Int?,
    ): List<Video>

    fun findNewestReady(pagination: OffsetPagination): List<Video>

    fun findRecentTeaserFilms(pagination: OffsetPagination): List<Video>

    fun findByStatus(status: VideoStatus): List<Video>

    fun delete(video: Video)
}
