package com.points.velurebackend.actor.internal.data.repositories

import com.points.velurebackend.actor.internal.data.entities.ActorEntity
import com.points.velurebackend.core.api.actor.ActorSummary
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

internal interface ActorRepository : JpaRepository<ActorEntity, UUID> {

    @Query(
        value = """
            SELECT id, full_name, avatar_url
            FROM actors
            WHERE lower(full_name) LIKE '%' || :query || '%'
               OR word_similarity(:query, lower(full_name)) >= 0.3
            ORDER BY word_similarity(:query, lower(full_name)) DESC, lower(full_name), id
            LIMIT :limit
        """,
        nativeQuery = true,
    )
    fun findActors(
        @Param("query") query: String,
        @Param("limit") limit: Int,
    ): List<ActorSummary>

    @Query(
        value = """
            SELECT
                a.id AS "id",
                a.full_name AS "fullName",
                a.birth_date AS "birthDate",
                a.birth_country AS "birthCountry",
                a.birth_city AS "birthCity",
                a.filmography_started_year AS "filmographyStartedYear",
                a.filmography_ended_year AS "filmographyEndedYear",
                a.biography AS "biography",
                a.avatar_url AS "avatarUrl",
                a.created_at AS "createdAt",
                a.updated_at AS "updatedAt",
                COUNT(DISTINCT av.video_id) AS "filmsCount"
            FROM actors a
            LEFT JOIN actor_videos av
                ON a.id = av.actor_id
            WHERE a.id = :id
            GROUP BY a.id
        """,
        nativeQuery = true
    )
    fun getActorDetailsProjectionById(
        @Param("id") id: UUID,
    ): ActorInfoDetailsProjection?

    @Query(
        value = """
            SELECT
                a.id AS "id",
                a.full_name AS "fullName",
                a.birth_date AS "birthDate",
                a.birth_country AS "birthCountry",
                a.birth_city AS "birthCity",
                a.filmography_started_year AS "filmographyStartedYear",
                a.filmography_ended_year AS "filmographyEndedYear",
                a.biography AS "biography",
                a.avatar_url AS "avatarUrl",
                a.created_at AS "createdAt",
                a.updated_at AS "updatedAt",
                COUNT(DISTINCT av.video_id) AS "filmsCount"
            FROM actors a
            LEFT JOIN actor_videos av ON a.id = av.actor_id
            WHERE a.id IN (:ids)
            GROUP BY a.id
        """,
        nativeQuery = true
    )
    fun findActorDetailsByIds(@Param("ids") ids: Collection<UUID>): List<ActorInfoDetailsProjection>

    @Query("SELECT actor.id FROM ActorEntity actor WHERE actor.id IN :ids")
    fun findExistingIds(@Param("ids") ids: Collection<UUID>): Set<UUID>

    @Query(
        value = """
            SELECT
                video.id AS "videoId",
                video.title AS "title",
                video.release_year AS "releaseYear",
                AVG(review.rating) AS "rating",
                CASE
                    WHEN video.preview_status = 'READY' THEN video.preview_object_key
                    ELSE NULL
                END AS "previewObjectKey",
                video.film_cover_url AS "filmCoverUrl"
            FROM actor_videos actor_video
            JOIN videos video ON video.id = actor_video.video_id
            LEFT JOIN video_reviews review ON review.video_id = video.id
            WHERE actor_video.actor_id = :actorId
              AND (
                  :query = ''
                  OR lower(video.title) LIKE concat('%', :query, '%')
                  OR word_similarity(:query, lower(video.title)) >= 0.3
              )
            GROUP BY video.id, video.title, video.release_year, video.preview_status, video.preview_object_key
            ORDER BY AVG(review.rating) DESC NULLS LAST, lower(video.title), video.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findActorVideos(
        @Param("actorId") actorId: UUID,
        @Param("query") query: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<ActorVideoProjection>

    @Query(
        value = """
            SELECT
                a.id AS "id",
                a.full_name AS "fullName",
                a.birth_date AS "birthDate",
                a.birth_country AS "birthCountry",
                a.birth_city AS "birthCity",
                a.filmography_started_year AS "filmographyStartedYear",
                a.filmography_ended_year AS "filmographyEndedYear",
                a.biography AS "biography",
                a.avatar_url AS "avatarUrl",
                a.created_at AS "createdAt",
                a.updated_at AS "updatedAt",
                COUNT(DISTINCT av.video_id) AS "filmsCount"
            FROM actors a
            LEFT JOIN actor_videos av
                ON a.id = av.actor_id
            WHERE (
                :query = ''
                OR lower(a.full_name) LIKE concat('%', :query, '%')
                OR word_similarity(:query, lower(a.full_name)) >= 0.3
            ) AND (
                (a.birth_date IS NULL AND :bornAfter IS NULL AND :bornBefore IS NULL)
                OR coalesce(a.birth_date, DATE '0001-01-01')
                    BETWEEN coalesce(:bornAfter,DATE '0001-01-01')
                    AND coalesce(:bornBefore, CURRENT_DATE)
            )
            GROUP BY a.id
            ORDER BY word_similarity(:query, lower(a.full_name)) DESC, a.id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun searchActorByQueryAndBirthDate(
        @Param("query") query: String,
        @Param("bornBefore") bornBefore: LocalDate?,
        @Param("bornAfter") bornAfter: LocalDate?,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<ActorInfoDetailsProjection>
}

interface ActorInfoDetailsProjection {
    val id: UUID
    val fullName: String
    var birthDate: LocalDate?
    var birthCountry: String?
    var birthCity: String?
    var filmographyStartedYear: Int?
    var filmographyEndedYear: Int?
    var biography: String
    var avatarUrl: String?
    var createdAt: Instant
    var updatedAt: Instant
    val filmsCount: Int
}

interface ActorVideoProjection {
    val videoId: UUID
    val title: String
    val releaseYear: Int
    val rating: Double?
    val previewObjectKey: String?
    val filmCoverUrl: String?
}
