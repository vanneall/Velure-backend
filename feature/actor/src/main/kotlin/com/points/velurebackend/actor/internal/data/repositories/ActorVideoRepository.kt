package com.points.velurebackend.actor.internal.data.repositories

import com.points.velurebackend.actor.internal.data.entities.ActorVideoEntity
import com.points.velurebackend.actor.internal.data.entities.ActorVideoId
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

internal interface ActorVideoRepository : JpaRepository<ActorVideoEntity, ActorVideoId> {
    fun findAllByIdActorId(actorId: UUID): List<ActorVideoEntity>

    fun findAllByIdActorIdIn(actorIds: Collection<UUID>): List<ActorVideoEntity>

    fun findAllByIdVideoIdIn(videoIds: Collection<UUID>): List<ActorVideoEntity>

    fun deleteAllByIdActorId(actorId: UUID)
}
