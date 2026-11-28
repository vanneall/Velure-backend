package com.points.velurebackend.video.internal.domain.repositories

import com.points.velurebackend.video.internal.domain.models.Video
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import java.util.UUID

internal interface VideoRepository {

    fun save(video: Video): Video

    fun findById(id: UUID): Video?

    fun existsById(id: UUID): Boolean

    fun findAllByIds(ids: Collection<UUID>): List<Video>

    fun findExistingIds(ids: Collection<UUID>): Set<UUID>

    fun findPage(page: Int, size: Int, query: String?, genre: String?): List<Video>

    fun findNewestReady(page: Int, size: Int): List<Video>

    fun findByStatus(status: VideoStatus): List<Video>

    fun delete(video: Video)
}
