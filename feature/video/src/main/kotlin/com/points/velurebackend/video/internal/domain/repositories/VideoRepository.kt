package com.points.velurebackend.video.internal.domain.repositories

import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import java.util.UUID

internal interface VideoRepository {

    fun save(video: Video): Video

    fun findById(id: UUID): Video?

    fun existsById(id: UUID): Boolean

    fun findAllByIds(ids: Collection<UUID>): List<Video>

    fun findExistingIds(ids: Collection<UUID>): Set<UUID>

    fun findPage(page: Int, size: Int, query: String?, genre: String?): List<Video>

    fun findPageByGenres(page: Int, size: Int, query: String?, genres: List<String>): List<Video>

    fun findPageByRatings(page: Int, size: Int, query: String?, genres: List<String>, ratings: List<Int>): List<Video>

    fun findPageByRanges(page: Int, size: Int, query: String?, genres: List<String>, ratings: List<Int>, minRating: Int?, yearFrom: Int?, yearTo: Int?): List<Video>

    fun findNewestReady(page: Int, size: Int): List<Video>

    fun findRecentTeaserFilms(limit: Int): List<Video>

    fun findByStatus(status: VideoStatus): List<Video>

    fun delete(video: Video)
}
