package com.points.velurebackend.video.internal.data.repositories

import com.points.velurebackend.video.internal.data.entities.VideoEntity
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

internal interface JpaVideoRepository : JpaRepository<VideoEntity, UUID> {

    fun findAllByOrderByCreatedAtDesc(pageable: Pageable): Slice<VideoEntity>
}
