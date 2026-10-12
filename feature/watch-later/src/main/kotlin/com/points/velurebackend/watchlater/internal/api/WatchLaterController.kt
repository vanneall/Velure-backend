package com.points.velurebackend.watchlater.internal.api

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.watchlater.internal.api.generated.WatchLaterApi
import com.points.velurebackend.watchlater.internal.api.generated.model.WatchLaterListResponse
import com.points.velurebackend.watchlater.internal.api.generated.model.WatchLaterVideoResponse
import com.points.velurebackend.watchlater.internal.domain.WatchLaterService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
internal class WatchLaterController(
    private val watchLater: WatchLaterService,
    private val currentUser: CurrentUserProvider
) : WatchLaterApi {

    override fun getApiV1WatchLater(
        page: Int,
        size: Int,
        query: String?,
        genre: String?
    ): ResponseEntity<WatchLaterListResponse> = ResponseEntity.ok(
        WatchLaterListResponse(
            items = watchLater.getVideos(
                userId = currentUser.requireId(),
                page = page,
                size = size,
                query = query,
                genre = genre
            ).map { it.toResponse() }
        )
    )

    override fun putApiV1WatchLaterByVideoId(videoId: UUID): ResponseEntity<Unit> {
        watchLater.add(currentUser.requireId(), videoId)
        return ResponseEntity.noContent().build()
    }

    override fun deleteApiV1WatchLaterByVideoId(videoId: UUID): ResponseEntity<Unit> {
        watchLater.remove(currentUser.requireId(), videoId)
        return ResponseEntity.noContent().build()
    }

    private fun VideoCatalogItem.toResponse() = WatchLaterVideoResponse(
        id = id,
        name = name,
        description = description,
        releaseYear = releaseYear,
        ageRating = ageRating,
        genres = genres,
        tags = tags,
        durationSeconds = durationSeconds,
        previewUrl = previewUrl,
        sizeBytes = sizeBytes,
        watchLater = true
    )
}
