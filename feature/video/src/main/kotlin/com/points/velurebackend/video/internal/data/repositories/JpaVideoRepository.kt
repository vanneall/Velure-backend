package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.data.entities.VideoEntity
import com.points.velurebackend.video.internal.domain.models.FilmSearchResult
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

internal interface JpaVideoRepository : JpaRepository<VideoEntity, UUID> {

    @Query(
        value = """
            SELECT id, title, film_cover_url,
                   CASE WHEN preview_status = 'READY' THEN preview_object_key END AS preview_key
            FROM videos
            WHERE status = 'READY' AND purpose = 'FILM' AND (
                lower(title) LIKE '%' || :query || '%'
                OR word_similarity(:query, lower(title)) >= 0.3
            )
            ORDER BY word_similarity(:query, lower(title)) DESC, lower(title), id
            LIMIT :limit
        """,
        nativeQuery = true,
    )
    fun findReadyFilmsByTitle(
        @Param("query") query: String,
        @Param("limit") limit: Int,
    ): List<FilmSearchResult>

    @Query("SELECT video.id FROM VideoEntity video WHERE video.id IN :ids")
    fun findExistingIds(@Param("ids") ids: Collection<UUID>): Set<UUID>

    @Query(value = "SELECT video_id FROM video_genres WHERE genre_id = :genreId ORDER BY video_id", nativeQuery = true)
    fun findVideoIdsByGenreId(@Param("genreId") genreId: UUID): List<UUID>

    fun findAllByStatus(status: VideoStatus): List<VideoEntity>

    @Query(
        value = """
            SELECT * FROM videos
            WHERE purpose = 'FILM'
            ORDER BY created_at DESC, id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findFilms(@Param("limit") limit: Int, @Param("offset") offset: Int): List<VideoEntity>

    @Query(
        value = """
            SELECT * FROM videos
            WHERE purpose = 'FILM' AND status = 'READY'
            ORDER BY created_at DESC, id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findNewestReady(@Param("limit") limit: Int, @Param("offset") offset: Int): List<VideoEntity>

    @Query(
        value = """
            SELECT film.* FROM videos film
            WHERE film.purpose = 'FILM' AND film.status = 'READY'
              AND (film.teaser_youtube_url IS NOT NULL OR EXISTS (
                  SELECT 1 FROM videos teaser
                  WHERE teaser.id = film.teaser_video_id AND teaser.purpose = 'TEASER' AND teaser.status = 'READY'
              ))
            ORDER BY film.created_at DESC, film.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findRecentTeaserFilms(@Param("limit") limit: Int, @Param("offset") offset: Int): List<VideoEntity>

    @Query(
        value = """
            SELECT *
            FROM videos
            WHERE purpose = 'FILM' AND (
                lower(title) LIKE concat('%', :query, '%')
                OR word_similarity(:query, lower(title)) >= 0.3
            )
            ORDER BY
                CASE WHEN lower(title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(title)) DESC,
                created_at DESC, id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun searchByOriginalName(
        @Param("query") query: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<VideoEntity>

    @Query(
        value = """
            SELECT video.* FROM videos video
            WHERE video.purpose = 'FILM' AND EXISTS (
                SELECT 1 FROM video_genres video_genre
                JOIN genres genre ON genre.id = video_genre.genre_id
                WHERE video_genre.video_id = video.id AND lower(genre.name) = :genre
            )
            ORDER BY video.created_at DESC, video.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findByGenre(
        @Param("genre") genre: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<VideoEntity>

    @Query(
        value = """
            SELECT video.* FROM videos video
            WHERE video.purpose = 'FILM' AND EXISTS (
                SELECT 1 FROM video_genres video_genre
                JOIN genres genre ON genre.id = video_genre.genre_id
                WHERE video_genre.video_id = video.id AND lower(genre.name) IN (:genres)
            )
            ORDER BY video.created_at DESC, video.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findByGenres(
        @Param("genres") genres: List<String>,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<VideoEntity>

    @Query(
        value = """
            SELECT video.* FROM videos video
            WHERE video.purpose = 'FILM' AND (
                lower(video.title) LIKE concat('%', :query, '%')
                OR word_similarity(:query, lower(video.title)) >= 0.3
            ) AND EXISTS (
                SELECT 1 FROM video_genres video_genre
                JOIN genres genre ON genre.id = video_genre.genre_id
                WHERE video_genre.video_id = video.id AND lower(genre.name) IN (:genres)
            )
            ORDER BY
                CASE WHEN lower(video.title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(video.title)) DESC,
                video.created_at DESC, video.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun searchByNameAndGenres(
        @Param("query") query: String,
        @Param("genres") genres: List<String>,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<VideoEntity>

    @Query(
        value = """
            SELECT video.* FROM videos video
            WHERE video.purpose = 'FILM' AND (
                :query = ''
                OR lower(video.title) LIKE concat('%', :query, '%')
                OR word_similarity(:query, lower(video.title)) >= 0.3
            )
            AND (
                :filterGenres = false
                OR EXISTS (
                    SELECT 1 FROM video_genres video_genre
                    JOIN genres genre ON genre.id = video_genre.genre_id
                    WHERE video_genre.video_id = video.id AND lower(genre.name) IN (:genres)
                )
            )
            AND floor((SELECT avg(review.rating) FROM video_reviews review WHERE review.video_id = video.id)) IN (:ratings)
            ORDER BY
                CASE WHEN :query = '' OR lower(video.title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(video.title)) DESC,
                video.created_at DESC, video.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findByRatings(
        @Param("query") query: String,
        @Param("genres") genres: List<String>,
        @Param("filterGenres") filterGenres: Boolean,
        @Param("ratings") ratings: List<Int>,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<VideoEntity>

    @Query(
        value = """
            SELECT video.* FROM videos video
            LEFT JOIN (
                SELECT video_id, avg(rating) AS average_rating
                FROM video_reviews
                GROUP BY video_id
            ) score ON score.video_id = video.id
            WHERE video.purpose = 'FILM' AND (
                :query = ''
                OR lower(video.title) LIKE concat('%', :query, '%')
                OR word_similarity(:query, lower(video.title)) >= 0.3
            )
            AND (
                :filterGenres = false
                OR EXISTS (
                    SELECT 1 FROM video_genres video_genre
                    JOIN genres genre ON genre.id = video_genre.genre_id
                    WHERE video_genre.video_id = video.id AND lower(genre.name) IN (:genres)
                )
            )
            AND (:filterRatings = false OR floor(score.average_rating) IN (:ratings))
            AND (:minRating = 0 OR score.average_rating >= :minRating)
            AND video.release_year BETWEEN :yearFrom AND :yearTo
            ORDER BY
                CASE WHEN :query = '' OR lower(video.title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(video.title)) DESC,
                video.created_at DESC, video.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findByRanges(
        @Param("query") query: String,
        @Param("genres") genres: List<String>,
        @Param("filterGenres") filterGenres: Boolean,
        @Param("ratings") ratings: List<Int>,
        @Param("filterRatings") filterRatings: Boolean,
        @Param("minRating") minRating: Int,
        @Param("yearFrom") yearFrom: Int,
        @Param("yearTo") yearTo: Int,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<VideoEntity>

    @Query(
        value = """
            SELECT video.* FROM videos video
            WHERE video.purpose = 'FILM' AND (
                lower(video.title) LIKE concat('%', :query, '%')
                OR word_similarity(:query, lower(video.title)) >= 0.3
            )
            AND EXISTS (
                SELECT 1 FROM video_genres video_genre
                JOIN genres genre ON genre.id = video_genre.genre_id
                WHERE video_genre.video_id = video.id AND lower(genre.name) = :genre
            )
            ORDER BY
                CASE WHEN lower(video.title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(video.title)) DESC,
                video.created_at DESC, video.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun searchByOriginalNameAndGenre(
        @Param("query") query: String,
        @Param("genre") genre: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<VideoEntity>
}
