package com.points.velurebackend.video.internal.api.controllers

import com.points.velurebackend.video.internal.api.generated.GenreApi
import com.points.velurebackend.video.internal.api.generated.model.GenreListResponse
import com.points.velurebackend.video.internal.api.generated.model.GenreRequest
import com.points.velurebackend.video.internal.api.generated.model.GenreResponse
import com.points.velurebackend.video.internal.domain.models.Genre
import com.points.velurebackend.video.internal.domain.services.GenreService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
internal class GenreController(
    private val genreService: GenreService
) : GenreApi {

    override fun getApiV1Genres(): ResponseEntity<GenreListResponse> = ResponseEntity.ok(
        GenreListResponse(items = genreService.getAll().map { it.toResponse() })
    )

    override fun postApiV1Genres(genreRequest: GenreRequest): ResponseEntity<GenreResponse> =
        ResponseEntity.status(HttpStatus.CREATED).body(
            genreService.create(genreRequest.name, genreRequest.videoIds.orEmpty()).toResponse()
        )

    override fun putApiV1GenresByGenreId(
        genreId: UUID,
        genreRequest: GenreRequest
    ): ResponseEntity<GenreResponse> = ResponseEntity.ok(
        genreService.update(genreId, genreRequest.name, genreRequest.videoIds).toResponse()
    )

    override fun deleteApiV1GenresByGenreId(genreId: UUID): ResponseEntity<Unit> {
        genreService.delete(genreId)
        return ResponseEntity.noContent().build()
    }

    private fun Genre.toResponse() = GenreResponse(id = id, name = name, videoIds = genreService.findVideoIds(id))
}
