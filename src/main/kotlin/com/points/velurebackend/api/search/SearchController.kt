package com.points.velurebackend.api.search

import com.fasterxml.jackson.annotation.JsonProperty
import com.points.velurebackend.video.VideoCatalog
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
class SearchController(
    private val jdbc: JdbcTemplate,
    private val videoCatalog: VideoCatalog,
) {
    @GetMapping("/api/v1/search")
    fun search(@RequestParam query: String): List<SearchItem> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.length > 255) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Search query is too long")

        val videos = jdbc.query(
            """
            SELECT id, title, film_cover_url, CASE WHEN preview_status = 'READY' THEN preview_object_key ELSE NULL END AS preview_key
            FROM videos
            WHERE status = 'READY' AND purpose = 'FILM' AND (
                lower(title) LIKE '%' || ? || '%'
                OR word_similarity(?, lower(title)) >= 0.3
            )
            ORDER BY word_similarity(?, lower(title)) DESC, lower(title), id
            LIMIT 6
            """.trimIndent(),
            { rs, _ -> SearchItem(
                id = UUID.fromString(rs.getString("id")),
                type = "film",
                text = rs.getString("title"),
                previewUrl = videoCatalog.createPreviewUrl(rs.getString("preview_key"))?.toString(),
                filmCoverUrl = rs.getString("film_cover_url"),
            ) },
            normalized, normalized, normalized,
        )
        val actors = jdbc.query(
            """
            SELECT id, full_name, avatar_url
            FROM actors
            WHERE lower(full_name) LIKE '%' || ? || '%'
                OR word_similarity(?, lower(full_name)) >= 0.3
            ORDER BY word_similarity(?, lower(full_name)) DESC, lower(full_name), id
            LIMIT 6
            """.trimIndent(),
            { rs, _ -> SearchItem(
                id = UUID.fromString(rs.getString("id")),
                type = "actor",
                text = rs.getString("full_name"),
                avatarUrl = rs.getString("avatar_url"),
            ) },
            normalized, normalized, normalized,
        )
        return videos + actors
    }
}

data class SearchItem(
    val id: UUID,
    val type: String,
    val text: String,
    @JsonProperty("preview_url") val previewUrl: String? = null,
    @JsonProperty("film_cover_url") val filmCoverUrl: String? = null,
    @JsonProperty("avatar_url") val avatarUrl: String? = null,
)
