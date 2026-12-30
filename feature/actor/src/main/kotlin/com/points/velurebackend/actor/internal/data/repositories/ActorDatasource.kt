package com.points.velurebackend.actor.internal.data.repositories

import com.points.velurebackend.actor.internal.data.entities.ActorEntity
import com.points.velurebackend.actor.internal.data.entities.ActorVideoEntity
import com.points.velurebackend.actor.internal.data.entities.ActorVideoId
import com.points.velurebackend.actor.internal.data.entityextensions.toEntity
import com.points.velurebackend.actor.internal.data.entityextensions.updateFrom
import com.points.velurebackend.actor.internal.domain.models.ActorBirthInfo
import com.points.velurebackend.actor.internal.domain.models.ActorDetails
import com.points.velurebackend.actor.internal.domain.models.ActorFilmography
import com.points.velurebackend.actor.internal.domain.models.ActorInput
import com.points.velurebackend.actor.internal.domain.models.ActorListItem
import com.points.velurebackend.actor.internal.domain.models.ActorUpdateInput
import com.points.velurebackend.actor.internal.domain.models.ActorVideoDetails
import com.points.velurebackend.actor.internal.errors.ActorNotFoundException
import com.points.velurebackend.actor.internal.errors.ActorVideoNotFoundException
import com.points.velurebackend.core.pagination.OffsetPagination
import com.points.velurebackend.core.uuid.UuidGenerator
import com.points.velurebackend.video.VideoCatalog
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.util.*

@Service
internal class ActorDatasource(
    private val uuidGenerator: UuidGenerator,
    private val actorRepository: ActorRepository,
    private val videoCatalog: VideoCatalog,
    private val actorVideoRepository: ActorVideoRepository,
) {

    @Transactional(readOnly = true)
    fun getActorDetails(id: UUID): ActorDetails {
        return actorRepository.getActorDetailsProjectionById(id)?.toActorDetails()
                ?: throw ActorNotFoundException(missingActorMessage(id))
    }

    @Transactional(readOnly = true)
    fun getActorDetails(ids: Collection<UUID>): List<ActorDetails> {
        val distinctIds = ids.distinct()
        if (distinctIds.isEmpty()) return emptyList()

        val actorsById = actorRepository.findActorDetailsByIds(distinctIds).associateBy { actor -> actor.id }
        return distinctIds.map { actorId ->
            actorsById[actorId]?.toActorDetails()
                ?: throw ActorNotFoundException(missingActorMessage(actorId))
        }
    }

    @Transactional(readOnly = true)
    fun findActorVideos(actorId: UUID, query: String, pagination: OffsetPagination): List<ActorVideoDetails> {
        if (!actorRepository.existsById(actorId)) {
            throw ActorNotFoundException(missingActorMessage(actorId))
        }

        return actorRepository.findActorVideos(
            actorId = actorId,
            query = query,
            limit = pagination.limit,
            offset = pagination.offset,
        ).map { video ->
            ActorVideoDetails(
                id = video.videoId,
                title = video.title,
                rating = video.rating,
                releaseYear = video.releaseYear,
                previewUrl = videoCatalog.createPreviewUrl(video.previewObjectKey),
                filmCoverUrl = video.filmCoverUrl?.let(java.net.URI::create),
            )
        }
    }

    @Transactional(readOnly = true)
    fun getActorsDetailsByQuery(
        query: String,
        pagination: OffsetPagination,
        bornAfter: LocalDate?,
        bornBefore: LocalDate?
    ): List<ActorListItem> {
        return actorRepository.searchActorByQueryAndBirthDate(
            query = query,
            bornBefore = bornBefore,
            bornAfter = bornAfter,
            limit = pagination.limit,
            offset = pagination.offset,
        ).map { actor ->
            actor.toActorListItem()
        }
    }

    @Transactional(readOnly = true)
    fun ensureAllVideosExist(videoIds: Collection<UUID>) {
        val requestedVideoIds = videoIds.toSet()
        val existingVideoIds = videoCatalog.findExistingIds(requestedVideoIds)
        requestedVideoIds.firstOrNull { it !in existingVideoIds }?.let { missingVideoId ->
            throw ActorVideoNotFoundException("Video with id=$missingVideoId was not found")
        }
    }


    @Transactional
    fun createActor(actorInput: ActorInput): ActorDetails {
        val actorEntity = actorInput.toEntity(
            id = uuidGenerator.generate(),
        )
        val actor = actorRepository.save(actorEntity)
        addActorInVideos(actorId = actor.id, videoIds = actorInput.filmography.videoIds)
        return actor.toActorInfoDetails(actorInput.filmography.videoIds.size)
    }

    @Transactional
    fun updateActor(updateInput: ActorUpdateInput): ActorDetails {
        val id = updateInput.id
        val input = updateInput.actor
        val actor = actorRepository.findById(id).orElseThrow {
            ActorNotFoundException(missingActorMessage(id))
        }
        actor.updateFrom(input = input, now = Instant.now())
        actorRepository.save(actor)
        actorVideoRepository.deleteAllByIdActorId(id)
        addActorInVideos(id, input.filmography.videoIds)
        return actor.toActorInfoDetails(input.filmography.videoIds.size)
    }

    @Transactional
    fun addActorInVideos(actorId: UUID, videoIds: Collection<UUID>) {
        val entities = videoIds.map { videoId ->
            ActorVideoEntity(
                id = ActorVideoId(actorId, videoId,)
            )
        }
        actorVideoRepository.saveAll(entities)
    }

    @Transactional
    fun deleteActorById(id: UUID) {
        if (!actorRepository.existsById(id)) {
            throw ActorNotFoundException(missingActorMessage(id))
        }
        actorRepository.deleteById(id)
    }

    @Transactional
    fun deleteActorsByIds(ids: Collection<UUID>) {
        val distinctIds = ids.distinct()
        if (distinctIds.isEmpty()) return

        val existingIds = actorRepository.findExistingIds(distinctIds)
        distinctIds.firstOrNull { it !in existingIds }?.let { missingId ->
            throw ActorNotFoundException(missingActorMessage(missingId))
        }

        actorRepository.deleteAllByIdInBatch(distinctIds)
    }
}

private fun missingActorMessage(id: UUID) = "Actor with id=$id was not found"

private fun ActorInfoDetailsProjection.toActorListItem(): ActorListItem =
    ActorListItem(
        id = id,
        fullName = fullName,
        birthInfo = ActorBirthInfo(
            date = birthDate,
            country = birthCountry,
            city = birthCity,
        ),
        biography = biography,
        avatarUrl = avatarUrl,
        filmography = ActorFilmography(
            filmsCount = filmsCount,
            startedYear = filmographyStartedYear,
            endedYear = filmographyEndedYear,
        ),
    )

private fun ActorInfoDetailsProjection.toActorDetails(): ActorDetails =
    ActorDetails(
        id = id,
        fullName = fullName,
        birthInfo = ActorBirthInfo(
            date = birthDate,
            country = birthCountry,
            city = birthCity,
        ),
        biography = biography,
        avatarUrl = avatarUrl,
        updatedAt = updatedAt,
        createdAt = createdAt,
        filmography = ActorFilmography(
            filmsCount = filmsCount,
            startedYear = filmographyStartedYear,
            endedYear = filmographyEndedYear,
        ),
    )

private fun ActorEntity.toActorInfoDetails(filmsCount: Int): ActorDetails = ActorDetails(
    id = id,
    fullName = fullName,
    birthInfo = ActorBirthInfo(
        date = birthDate,
        country = birthCountry,
        city = birthCity,
    ),
    biography = biography,
    avatarUrl = avatarUrl,
    filmography = ActorFilmography(
        filmsCount = filmsCount,
        startedYear = filmographyStartedYear,
        endedYear = filmographyEndedYear,
    ),
    createdAt = createdAt,
    updatedAt = updatedAt,
)
