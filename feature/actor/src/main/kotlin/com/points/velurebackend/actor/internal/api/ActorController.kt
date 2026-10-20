package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.api.generated.ActorApi
import com.points.velurebackend.actor.internal.api.generated.model.ActorFilmResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorListItemResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorListResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorRequest
import com.points.velurebackend.actor.internal.api.generated.model.ActorResponse
import com.points.velurebackend.actor.internal.domain.ActorDetails
import com.points.velurebackend.actor.internal.domain.ActorInput
import com.points.velurebackend.actor.internal.domain.ActorListItem
import com.points.velurebackend.actor.internal.domain.ActorService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

@RestController
internal class ActorController(private val service: ActorService) : ActorApi {

    override fun getApiV1Actors(
        page: Int, size: Int, query: String?, bornAfter: LocalDate?, bornBefore: LocalDate?
    ): ResponseEntity<ActorListResponse> =
        ResponseEntity.ok(ActorListResponse(service.list(page, size, query, bornAfter, bornBefore).map { it.toResponse() }))

    override fun getApiV1ActorsByActorId(actorId: UUID): ResponseEntity<ActorResponse> =
        ResponseEntity.ok(service.get(actorId).toResponse())

    override fun postApiV1Actors(actorRequest: ActorRequest): ResponseEntity<ActorResponse> =
        ResponseEntity.status(HttpStatus.CREATED).body(service.create(actorRequest.toInput()).toResponse())

    override fun putApiV1ActorsByActorId(
        actorId: UUID,
        actorRequest: ActorRequest
    ): ResponseEntity<ActorResponse> = ResponseEntity.ok(service.update(actorId, actorRequest.toInput()).toResponse())

    override fun deleteApiV1ActorsByActorId(actorId: UUID): ResponseEntity<Unit> {
        service.delete(actorId)
        return ResponseEntity.noContent().build()
    }

    private fun ActorRequest.toInput() = ActorInput(
        fullName, birthYear, country, biography, avatarUrl?.toString(), videoIds.toList(), birthDate
    )

    private fun ActorListItem.toResponse() = ActorListItemResponse(
        id = actor.id, fullName = actor.fullName, birthYear = actor.birthYear, birthDate = actor.birthDate,
        country = actor.country, biography = actor.biography,
        avatarUrl = actor.avatarUrl?.let(java.net.URI::create), filmsCount = filmsCount.toInt()
    )

    private fun ActorDetails.toResponse() = ActorResponse(
        id = actor.id, fullName = actor.fullName, birthYear = actor.birthYear, birthDate = actor.birthDate,
        country = actor.country, biography = actor.biography,
        avatarUrl = actor.avatarUrl?.let(java.net.URI::create),
        films = films.map { ActorFilmResponse(it.id, it.name, it.releaseYear, it.genres, it.previewUrl) },
        createdAt = actor.createdAt.atOffset(ZoneOffset.UTC),
        updatedAt = actor.updatedAt.atOffset(ZoneOffset.UTC)
    )
}
