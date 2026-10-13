package com.points.velurebackend.actor.internal.data

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.io.Serializable
import java.util.UUID

@Embeddable
internal data class ActorVideoId(
    @Column(name = "actor_id") var actorId: UUID = UUID.randomUUID(),
    @Column(name = "video_id") var videoId: UUID = UUID.randomUUID()
) : Serializable

@Entity
@Table(name = "actor_videos")
internal class ActorVideoEntity(
    @EmbeddedId var id: ActorVideoId = ActorVideoId()
)
