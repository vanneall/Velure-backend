package com.points.velurebackend.watchlater.internal.data

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

internal interface WatchLaterRepository : JpaRepository<WatchLaterEntity, WatchLaterId> {

    @Modifying
    @Query(
        value = """
            INSERT INTO user_watch_later (user_id, video_id)
            VALUES (:userId, :videoId)
            ON CONFLICT (user_id, video_id) DO NOTHING
        """,
        nativeQuery = true
    )
    fun add(@Param("userId") userId: UUID, @Param("videoId") videoId: UUID): Int

    @Modifying
    @Query(
        value = "DELETE FROM user_watch_later WHERE user_id = :userId AND video_id = :videoId",
        nativeQuery = true
    )
    fun remove(@Param("userId") userId: UUID, @Param("videoId") videoId: UUID): Int

    @Modifying
    @Query(
        value = "DELETE FROM user_watch_later WHERE user_id = :userId",
        nativeQuery = true
    )
    fun clear(@Param("userId") userId: UUID): Int

    @Query(
        value = """
            SELECT entry.video_id
            FROM user_watch_later entry
            WHERE entry.user_id = :userId AND entry.video_id IN (:videoIds)
        """,
        nativeQuery = true
    )
    fun findContainedVideoIds(
        @Param("userId") userId: UUID,
        @Param("videoIds") videoIds: Collection<UUID>
    ): List<UUID>

    @Query(
        value = """
            SELECT entry.video_id
            FROM user_watch_later entry
            WHERE entry.user_id = :userId
            ORDER BY entry.created_at DESC, entry.video_id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findVideoIds(
        @Param("userId") userId: UUID,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<UUID>

    @Query(
        value = """
            SELECT entry.video_id
            FROM user_watch_later entry
            JOIN videos video ON video.id = entry.video_id
            WHERE entry.user_id = :userId
              AND (
                  lower(video.title) LIKE concat('%', :query, '%')
                  OR word_similarity(:query, lower(video.title)) >= 0.3
              )
            ORDER BY
                CASE WHEN lower(video.title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(video.title)) DESC,
                entry.created_at DESC,
                entry.video_id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun searchVideoIds(
        @Param("userId") userId: UUID,
        @Param("query") query: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<UUID>

    @Query(
        value = """
            SELECT entry.video_id
            FROM user_watch_later entry
            WHERE entry.user_id = :userId
              AND EXISTS (
                  SELECT 1 FROM video_genres video_genre
                  JOIN genres genre ON genre.id = video_genre.genre_id
                  WHERE video_genre.video_id = entry.video_id AND lower(genre.name) = :genre
              )
            ORDER BY entry.created_at DESC, entry.video_id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findVideoIdsByGenre(
        @Param("userId") userId: UUID,
        @Param("genre") genre: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<UUID>

    @Query(
        value = """
            SELECT entry.video_id
            FROM user_watch_later entry
            JOIN videos video ON video.id = entry.video_id
            WHERE entry.user_id = :userId
              AND (
                  lower(video.title) LIKE concat('%', :query, '%')
                  OR word_similarity(:query, lower(video.title)) >= 0.3
              )
              AND EXISTS (
                  SELECT 1 FROM video_genres video_genre
                  JOIN genres genre ON genre.id = video_genre.genre_id
                  WHERE video_genre.video_id = entry.video_id AND lower(genre.name) = :genre
              )
            ORDER BY
                CASE WHEN lower(video.title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(video.title)) DESC,
                entry.created_at DESC,
                entry.video_id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun searchVideoIdsByGenre(
        @Param("userId") userId: UUID,
        @Param("query") query: String,
        @Param("genre") genre: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<UUID>
}
