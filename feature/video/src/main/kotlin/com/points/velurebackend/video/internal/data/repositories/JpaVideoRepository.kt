package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.data.entities.VideoEntity
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

internal interface JpaVideoRepository : JpaRepository<VideoEntity, UUID> {

    fun findAllByOrderByCreatedAtDesc(pageable: Pageable): Slice<VideoEntity>

    @Query(
        value = """
            SELECT *
            FROM videos
            WHERE lower(original_name) LIKE concat('%', :query, '%')
               OR word_similarity(:query, lower(original_name)) >= 0.3
            ORDER BY
                CASE WHEN lower(original_name) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(original_name)) DESC,
                created_at DESC
        """,
        nativeQuery = true
    )
    fun searchByOriginalName(
        @Param("query") query: String,
        pageable: Pageable
    ): Slice<VideoEntity>
}
