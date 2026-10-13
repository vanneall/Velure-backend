package com.points.velurebackend.actor.internal.data

import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

internal interface ActorRepository : JpaRepository<ActorEntity, UUID> {
    fun findAllByOrderByFullNameAsc(pageable: Pageable): Slice<ActorEntity>
    fun findByFullNameContainingIgnoreCaseOrderByFullNameAsc(query: String, pageable: Pageable): Slice<ActorEntity>
}

internal interface ActorVideoRepository : JpaRepository<ActorVideoEntity, ActorVideoId> {
    fun findAllByIdActorId(actorId: UUID): List<ActorVideoEntity>
    fun findAllByIdVideoIdIn(videoIds: Collection<UUID>): List<ActorVideoEntity>
    fun countByIdActorId(actorId: UUID): Long
    fun deleteAllByIdActorId(actorId: UUID)
}
