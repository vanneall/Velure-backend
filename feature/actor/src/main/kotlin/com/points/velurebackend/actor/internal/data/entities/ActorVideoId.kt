package com.points.velurebackend.actor.internal.data.entities

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import java.io.Serializable
import java.util.UUID

@Embeddable
internal data class ActorVideoId(
    @Column(name = "actor_id") var actorId: UUID = UUID.randomUUID(),
    @Column(name = "video_id") var videoId: UUID = UUID.randomUUID(),
) : Serializable
