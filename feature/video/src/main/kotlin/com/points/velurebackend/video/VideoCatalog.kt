package com.points.velurebackend.video

import java.net.URI
import java.util.UUID

interface VideoCatalog {

    fun findFilms(query: String, limit: Int): List<FilmMatch>

    fun exists(videoId: UUID): Boolean

    fun findExistingIds(videoIds: Collection<UUID>): Set<UUID>

    fun findByIds(videoIds: List<UUID>): List<VideoCatalogItem>

    fun createPreviewUrl(previewObjectKey: String?): URI?
}

data class VideoCatalogItem(
    val id: UUID,
    val name: String,
    val description: String,
    val releaseYear: Int,
    val ageRating: Int,
    val genres: List<String>,
    val tags: List<String>,
    val durationSeconds: Long?,
    val previewUrl: URI?,
    val sizeBytes: Long,
    val filmCoverUrl: URI? = null
)

data class FilmMatch(
    val id: UUID,
    val title: String,
    val filmCoverUrl: String?,
    val previewUrl: URI?,
)
