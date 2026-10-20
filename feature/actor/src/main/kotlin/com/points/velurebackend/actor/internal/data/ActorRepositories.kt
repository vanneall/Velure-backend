package com.points.velurebackend.actor.internal.data

import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

internal interface ActorRepository : JpaRepository<ActorEntity, UUID> {
    fun findAllByOrderByFullNameAsc(pageable: Pageable): Slice<ActorEntity>

    @Query(
        value = """
            SELECT *
            FROM actors
            WHERE lower(full_name) LIKE concat('%', :query, '%')
               OR word_similarity(:query, lower(full_name)) >= 0.3
            ORDER BY
                CASE WHEN lower(full_name) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(full_name)) DESC,
                full_name ASC
        """,
        nativeQuery = true
    )
    fun searchByFullName(@Param("query") query: String, pageable: Pageable): Slice<ActorEntity>

    @Query(
        value = """
            SELECT *
            FROM actors
            WHERE (:query = ''
                OR lower(full_name) LIKE concat('%', :query, '%')
                OR word_similarity(:query, lower(full_name)) >= 0.3)
              -- For legacy actors without a full date, include the year if any day in it matches the range.
              AND (:bornAfter = ''
                OR COALESCE(birth_date, make_date(birth_year, 12, 31)) >= CAST(NULLIF(:bornAfter, '') AS DATE))
              AND (:bornBefore = ''
                OR COALESCE(birth_date, make_date(birth_year, 1, 1)) <= CAST(NULLIF(:bornBefore, '') AS DATE))
            ORDER BY
                CASE WHEN :query <> '' AND lower(full_name) LIKE concat('%', :query, '%') THEN 0 ELSE 1 END,
                word_similarity(:query, lower(full_name)) DESC,
                full_name ASC
        """,
        nativeQuery = true
    )
    fun filterByNameAndBirthDate(
        @Param("query") query: String,
        @Param("bornAfter") bornAfter: String,
        @Param("bornBefore") bornBefore: String,
        pageable: Pageable
    ): Slice<ActorEntity>
}

internal interface ActorVideoRepository : JpaRepository<ActorVideoEntity, ActorVideoId> {
    fun findAllByIdActorId(actorId: UUID): List<ActorVideoEntity>
    fun findAllByIdVideoIdIn(videoIds: Collection<UUID>): List<ActorVideoEntity>
    fun countByIdActorId(actorId: UUID): Long
    fun deleteAllByIdActorId(actorId: UUID)
}
