package com.points.velurebackend.video.internal.domain.repositories

import com.points.velurebackend.video.internal.domain.models.Video
import java.util.UUID

internal interface VideoRepository {

    fun save(video: Video): Video

    fun findById(id: UUID): Video?

    fun findPage(page: Int, size: Int, query: String?, genre: String?): List<Video>

    fun delete(video: Video)
}
