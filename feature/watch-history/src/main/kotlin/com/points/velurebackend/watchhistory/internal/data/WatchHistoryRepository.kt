package com.points.velurebackend.watchhistory.internal.data

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

internal interface WatchHistoryRepository : JpaRepository<WatchHistoryEntity, WatchHistoryId> {

    @Query(
        value = """
            SELECT COUNT(*) FILTER (WHERE completed) AS "completedVideosCount",
                   COALESCE(SUM(position_seconds), 0)::BIGINT AS "watchedSeconds"
            FROM user_watch_history
            WHERE user_id = :userId
        """,
        nativeQuery = true,
    )
    fun getStatistics(@Param("userId") userId: UUID): WatchHistoryStatisticsProjection

    @Modifying
    @Query(
        value = """
            INSERT INTO user_watch_history (
                user_id, video_id, position_seconds, completed, completed_at
            ) VALUES (
                :userId, :videoId, :positionSeconds, :completed,
                CASE WHEN :completed THEN CURRENT_TIMESTAMP ELSE NULL END
            )
            ON CONFLICT (user_id, video_id) DO UPDATE SET
                position_seconds = EXCLUDED.position_seconds,
                completed = user_watch_history.completed OR EXCLUDED.completed,
                updated_at = CURRENT_TIMESTAMP,
                completed_at = CASE
                    WHEN user_watch_history.completed THEN user_watch_history.completed_at
                    WHEN EXCLUDED.completed THEN CURRENT_TIMESTAMP
                    ELSE NULL
                END
        """,
        nativeQuery = true
    )
    fun upsert(
        @Param("userId") userId: UUID,
        @Param("videoId") videoId: UUID,
        @Param("positionSeconds") positionSeconds: Long,
        @Param("completed") completed: Boolean
    ): Int

    @Modifying
    @Query(
        value = "DELETE FROM user_watch_history WHERE user_id = :userId AND video_id = :videoId",
        nativeQuery = true
    )
    fun remove(@Param("userId") userId: UUID, @Param("videoId") videoId: UUID): Int

    @Modifying
    @Query(
        value = "DELETE FROM user_watch_history WHERE user_id = :userId",
        nativeQuery = true
    )
    fun clear(@Param("userId") userId: UUID): Int

    @Query("SELECT history FROM WatchHistoryEntity history WHERE history.id.userId = :userId AND history.id.videoId IN :videoIds")
    fun findProgress(
        @Param("userId") userId: UUID,
        @Param("videoIds") videoIds: Collection<UUID>
    ): List<WatchHistoryEntity>

    @Query(
        value = """
            SELECT history.video_id FROM user_watch_history history
            WHERE history.user_id = :userId
            ORDER BY history.updated_at DESC, history.video_id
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
            SELECT history.video_id FROM user_watch_history history
            JOIN videos video ON video.id = history.video_id
            WHERE history.user_id = :userId
              AND history.position_seconds > 0
              AND history.completed = false
              AND video.status = 'READY'
            ORDER BY history.updated_at DESC, history.video_id
            LIMIT :limit OFFSET :offset
        """,
        nativeQuery = true
    )
    fun findContinueVideoIds(
        @Param("userId") userId: UUID,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<UUID>

    @Query(
        value = """
            SELECT history.video_id
            FROM user_watch_history history
            JOIN videos video ON video.id = history.video_id
            WHERE history.user_id = :userId
              AND (lower(video.title) LIKE concat('%', :query, '%')
                   OR word_similarity(:query, lower(video.title)) >= 0.3)
            ORDER BY
                CASE WHEN lower(video.title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(video.title)) DESC,
                history.updated_at DESC,
                history.video_id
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
            SELECT history.video_id FROM user_watch_history history
            WHERE history.user_id = :userId
              AND EXISTS (
                  SELECT 1 FROM video_genres video_genre
                  JOIN genres genre ON genre.id = video_genre.genre_id
                  WHERE video_genre.video_id = history.video_id AND lower(genre.name) = :genre
              )
            ORDER BY history.updated_at DESC, history.video_id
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
            SELECT history.video_id
            FROM user_watch_history history
            JOIN videos video ON video.id = history.video_id
            WHERE history.user_id = :userId
              AND (lower(video.title) LIKE concat('%', :query, '%')
                   OR word_similarity(:query, lower(video.title)) >= 0.3)
              AND EXISTS (
                  SELECT 1 FROM video_genres video_genre
                  JOIN genres genre ON genre.id = video_genre.genre_id
                  WHERE video_genre.video_id = history.video_id AND lower(genre.name) = :genre
              )
            ORDER BY
                CASE WHEN lower(video.title) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(video.title)) DESC,
                history.updated_at DESC,
                history.video_id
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
