package com.points.velurebackend.actor.internal.data.entities

import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "actor_videos")
internal class ActorVideoEntity(
    @EmbeddedId var id: ActorVideoId = ActorVideoId()
)
