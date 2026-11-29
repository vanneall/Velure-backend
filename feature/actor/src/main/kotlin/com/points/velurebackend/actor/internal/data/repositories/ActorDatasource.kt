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
import com.points.velurebackend.core.db.withEntity
import com.points.velurebackend.core.uuid.UuidGenerator
import com.points.velurebackend.video.VideoCatalog
import org.springframework.data.domain.Pageable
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
            ?: throw NoSuchElementException("Entity with id=$id was not found")
    }

    @Transactional(readOnly = true)
    fun getActorDetails(ids: Collection<UUID>): List<ActorDetails> {
        val distinctIds = ids.distinct()
        if (distinctIds.isEmpty()) return emptyList()

        val actorsById = actorRepository.findActorDetailsByIds(distinctIds).associateBy { actor -> actor.id }
        val missingId = distinctIds.firstOrNull { actorId -> actorId !in actorsById }
        if (missingId != null) {
            throw NoSuchElementException("Entity with id=$missingId was not found")
        }

        return distinctIds.map { actorId -> requireNotNull(actorsById[actorId]).toActorDetails() }
    }

    @Transactional(readOnly = true)
    fun findActorVideos(actorId: UUID, query: String, limit: Int, offset: Int): List<ActorVideoDetails> {
        if (!actorRepository.existsById(actorId)) {
            throw NoSuchElementException("Entity with id=$actorId was not found")
        }

        return actorRepository.findActorVideos(
            actorId = actorId,
            query = query,
            limit = limit,
            offset = offset,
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
        pageable: Pageable,
        bornAfter: LocalDate?,
        bornBefore: LocalDate?
    ): List<ActorListItem> {
        return actorRepository.searchActorByQueryAndBirthDate(
            query = query,
            bornBefore = bornBefore,
            bornAfter = bornAfter,
            pageable = pageable
        ).content.map { actor ->
            actor.toActorListItem()
        }
    }

    @Transactional(readOnly = true)
    fun ensureAllVideosExist(videoIds: Collection<UUID>) {
        val requestedVideoIds = videoIds.toSet()
        val existingVideoIds = videoCatalog.findExistingIds(requestedVideoIds)
        val missingVideoId = requestedVideoIds.firstOrNull { videoId -> videoId !in existingVideoIds }
        if (missingVideoId != null) {
            throw NoSuchElementException("Entity with id=$missingVideoId was not found")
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
        return actorRepository.withEntity(id) { actor ->
            actor.updateFrom(
                input = input,
                now = Instant.now()
            )
            actorRepository.save(actor)
            actorVideoRepository.deleteAllByIdActorId(id)
            addActorInVideos(id, input.filmography.videoIds)
            actor
        }.toActorInfoDetails(updateInput.actor.filmography.videoIds.size)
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
            throw NoSuchElementException("Entity with id=$id was not found")
        }
        actorRepository.deleteById(id)
    }

    @Transactional
    fun deleteActorsByIds(ids: Collection<UUID>) {
        val distinctIds = ids.distinct()
        if (distinctIds.isEmpty()) return

        val existingIds = actorRepository.findExistingIds(distinctIds)
        val missingId = distinctIds.firstOrNull { actorId -> actorId !in existingIds }
        if (missingId != null) {
            throw NoSuchElementException("Entity with id=$missingId was not found")
        }

        actorRepository.deleteAllByIdInBatch(distinctIds)
    }
}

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
