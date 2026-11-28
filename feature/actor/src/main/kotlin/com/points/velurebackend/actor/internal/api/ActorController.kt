package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.api.generated.ActorApi
import com.points.velurebackend.actor.internal.api.generated.model.ActorListResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorListQuery
import com.points.velurebackend.actor.internal.api.generated.model.ActorRequest
import com.points.velurebackend.actor.internal.api.generated.model.ActorResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorVideoListResponse
import com.points.velurebackend.actor.internal.api.generated.model.ActorVideoQuery
import com.points.velurebackend.actor.internal.api.extensions.toInput
import com.points.velurebackend.actor.internal.api.extensions.toUpdateInput
import com.points.velurebackend.actor.internal.api.extensions.toResponse
import com.points.velurebackend.actor.internal.api.extensions.toListItemResponse
import com.points.velurebackend.actor.internal.domain.services.ActorService
import com.points.velurebackend.core.logging.handle
import com.points.velurebackend.core.logging.runBlockingWithLoggingContext
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Validated
internal class ActorController(
    private val actorService: ActorService,
) : ActorApi {

    override fun getApiV1ActorsByActorId(actorId: UUID): ResponseEntity<ActorResponse> =
        runBlockingWithLoggingContext {
            handle(
                process = { actorService.getActorDetailsById(id = actorId) },
                respond = { actor -> ResponseEntity.ok(actor.toResponse()) },
            )
        }

    override fun getApiV1ActorsByActorIdVideos(
        actorId: UUID,
        actorVideoQuery: ActorVideoQuery,
    ): ResponseEntity<ActorVideoListResponse> =
        runBlockingWithLoggingContext {
            handle(
                map = { actorVideoQuery.toInput(actorId = actorId) },
                process = { actorVideoInput -> actorService.getActorVideos(input = actorVideoInput) },
                respond = { videos ->
                    ResponseEntity.ok(
                        ActorVideoListResponse(
                            items = videos.map { video -> video.toResponse() },
                        )
                    )
                },
            )
        }

    override fun getApiV1ActorsByIds(ids: Set<UUID>): ResponseEntity<ActorListResponse> =
        runBlockingWithLoggingContext {
            handle(
                process = { actorService.getActorDetailsByIds(ids = ids.toList()) },
                respond = { actors ->
                    ResponseEntity.ok(
                        ActorListResponse(items = actors.map { actor -> actor.toListItemResponse() })
                    )
                },
            )
        }

    override fun getApiV1Actors(actorListQuery: ActorListQuery): ResponseEntity<ActorListResponse> =
        runBlockingWithLoggingContext {
            handle(
                map = { actorListQuery.toInput() },
                process = { actorListInput -> actorService.getActorDetails(input = actorListInput) },
                respond = { actors ->
                    ResponseEntity.ok(ActorListResponse(items = actors.map { actor -> actor.toResponse() }))
                },
            )
        }

    override fun postApiV1Actors(actorRequest: ActorRequest): ResponseEntity<ActorResponse> =
        runBlockingWithLoggingContext {
            handle(
                map = { actorRequest.toInput() },
                process = { actorInput -> actorService.createActor(input = actorInput) },
                respond = { actor -> ResponseEntity.status(HttpStatus.CREATED).body(actor.toResponse()) },
            )
        }

    override fun putApiV1ActorsByActorId(
        actorId: UUID,
        actorRequest: ActorRequest
    ): ResponseEntity<ActorResponse> = runBlockingWithLoggingContext {
        handle(
            map = { actorRequest.toUpdateInput(actorId = actorId) },
            process = { updateInput -> actorService.updateActor(input = updateInput) },
            respond = { actor -> ResponseEntity.ok(actor.toResponse()) },
        )
    }

    override fun deleteApiV1ActorsByActorId(actorId: UUID): ResponseEntity<Unit> = runBlockingWithLoggingContext {
        handle(
            process = { actorService.deleteActorById(id = actorId) },
            respond = { ResponseEntity.noContent().build() },
        )
    }

    override fun deleteApiV1Actors(ids: Set<UUID>): ResponseEntity<Unit> = runBlockingWithLoggingContext {
        handle(
            process = { actorService.deleteActorsByIds(ids = ids.toList()) },
            respond = { ResponseEntity.noContent().build() },
        )
    }
}
