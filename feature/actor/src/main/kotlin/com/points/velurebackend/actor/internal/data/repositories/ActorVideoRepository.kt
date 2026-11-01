package com.points.velurebackend.actor.internal.data.repositories

import com.points.velurebackend.actor.internal.data.entities.ActorVideoEntity
import com.points.velurebackend.actor.internal.data.entities.ActorVideoId
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

internal interface ActorVideoRepository : JpaRepository<ActorVideoEntity, ActorVideoId> {
    fun findAllByIdActorId(actorId: UUID): List<ActorVideoEntity>

    fun findAllByIdVideoIdIn(videoIds: Collection<UUID>): List<ActorVideoEntity>

    @Query(
        """
        SELECT link.id.actorId AS actorId, COUNT(link) AS count
        FROM ActorVideoEntity link
        WHERE link.id.actorId IN :actorIds
        GROUP BY link.id.actorId
        """
    )
    fun countByIdActorIdIn(
        @Param("actorIds") actorIds: Collection<UUID>,
    ): List<ActorVideoCount>

    fun deleteAllByIdActorId(actorId: UUID)
}
