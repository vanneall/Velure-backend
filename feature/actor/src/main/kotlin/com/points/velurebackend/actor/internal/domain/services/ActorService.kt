package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.data.entities.ActorEntity
import com.points.velurebackend.actor.internal.data.entities.ActorVideoEntity
import com.points.velurebackend.actor.internal.data.entities.ActorVideoId
import com.points.velurebackend.actor.internal.data.entityextensions.toEntity
import com.points.velurebackend.actor.internal.data.entityextensions.updateFrom
import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.actor.internal.data.repositories.ActorVideoRepository
import com.points.velurebackend.core.api.actor.ActorRegistry
import com.points.velurebackend.core.api.actor.ActorSummary
import com.points.velurebackend.core.db.DEFAULT_DB_BATCH_SIZE
import com.points.velurebackend.core.db.findAllByIdInBatches
import com.points.velurebackend.core.db.withEntity
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.core.uuid.UuidGenerator
import com.points.velurebackend.actor.internal.domain.models.ActorDetails
import com.points.velurebackend.actor.internal.domain.models.ActorInput
import com.points.velurebackend.actor.internal.domain.models.ActorUpdateInput
import com.points.velurebackend.actor.internal.domain.models.ActorListInput
import com.points.velurebackend.actor.internal.domain.models.ActorListItem
import com.points.velurebackend.actor.internal.domain.models.ActorFilmography
import com.points.velurebackend.actor.internal.domain.models.ActorBirthInfo
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.Locale
import java.util.UUID

@Service
internal class ActorService(
    private val actors: ActorRepository,
    private val actorVideos: ActorVideoRepository,
    private val videos: VideoCatalog,
    private val actorValidator: ActorValidator,
    private val uuidGenerator: UuidGenerator
) : ActorRegistry {

    @Transactional
    fun create(input: ActorInput): ActorDetails {
        actorValidator.validate(input)
        val now = Instant.now()
        val actor = actors.save(
            input.toEntity(
                id = uuidGenerator.generate(),
                now = now,
            )
        )
        syncVideos(actor.id, input.filmography.videoIds)
        logger.info {
            "Actor created: actor_id=${actor.id}, videos_count=${input.filmography.videoIds.size}"
        }
        return details(actor)
    }

    @Transactional
    fun update(updateInput: ActorUpdateInput): ActorDetails {
        val id = updateInput.id
        val input = updateInput.actor
        actorValidator.validate(input)
        return actors.withEntity(id) { actor ->
            actor.updateFrom(
                input = input,
                now = Instant.now()
            )
            actors.save(actor)

            syncVideos(id, input.filmography.videoIds)
            logger.info {
                "Actor updated: actor_id=$id, videos_count=${input.filmography.videoIds.size}"
            }
            details(actor)
        }
    }

    @Transactional(readOnly = true)
    fun get(id: UUID): ActorDetails {
        return actors.withEntity(id) { actor ->
            val details = details(actor)
            logger.debug {
                "Actor details loaded: actor_id=$id, films_count=${details.filmography.filmsCount}"
            }
            details
        }
    }

    @Transactional(readOnly = true)
    fun list(input: ActorListInput): List<ActorListItem> {
        val normalizedQuery = validateListInput(input)
        val pageable = PageRequest.of(input.page, input.size)
        val actorEntities = findActors(input, normalizedQuery, pageable).content
        val actorIds = actorEntities.map(ActorEntity::id)
        val linksByActorId = (if (actorIds.isEmpty()) emptyList() else actorVideos.findAllByIdActorIdIn(actorIds))
            .groupBy { link -> link.id.actorId }
        val videosById = findVideosByIds(
            linksByActorId.values.flatten().map { link -> link.id.videoId }
        ).associateBy(VideoCatalogItem::id)
        val items = actorEntities.map { actor ->
            ActorListItem(
                id = actor.id,
                fullName = actor.fullName,
                birthInfo = ActorBirthInfo(
                    year = actor.birthYear,
                    date = actor.birthDate,
                    country = actor.birthCountry,
                    city = actor.birthCity,
                ),
                biography = actor.biography,
                avatarUrl = actor.avatarUrl,
                filmography = ActorFilmography.from(
                    linksByActorId[actor.id].orEmpty().mapNotNull { link -> videosById[link.id.videoId] },
                    startedYear = actor.filmographyStartedYear,
                    endedYear = actor.filmographyEndedYear,
                ),
            )
        }
        logger.debug {
            "Actors listed: page=${input.page}, size=${input.size}, " +
                "query=${normalizedQuery ?: "-"}, result_count=${items.size}"
        }
        return items
    }

    @Transactional
    fun delete(id: UUID) {
        actors.withEntity(id) { actor ->
            actors.delete(actor)
            logger.info { "Actor deleted: actor_id=$id" }
        }
    }

    @Transactional(readOnly = true)
    override fun findByVideoIds(videoIds: Collection<UUID>): Map<UUID, List<ActorSummary>> {
        if (videoIds.isEmpty()) {
            return emptyMap()
        }

        val actorsByVideo = mutableMapOf<UUID, MutableList<ActorSummary>>()
        videoIds
            .distinct()
            .chunked(DEFAULT_DB_BATCH_SIZE)
            .forEach { videoIdsBatch ->
                val links = actorVideos.findAllByIdVideoIdIn(videoIdsBatch)
                val actorsById = actors
                    .findAllByIdInBatches(links.map { link -> link.id.actorId })
                    .associateBy { actor -> actor.id }

                links.forEach { link ->
                    val actor = actorsById[link.id.actorId] ?: return@forEach
                    actorsByVideo
                        .getOrPut(link.id.videoId) { mutableListOf() }
                        .add(
                            ActorSummary(
                                id = actor.id,
                                fullName = actor.fullName,
                                avatarUrl = actor.avatarUrl,
                            )
                        )
                }
            }
        val sortedActorsByVideo = actorsByVideo.mapValues { (_, actorSummaries) ->
            actorSummaries.sortedBy { actorSummary -> actorSummary.fullName }
        }
        logger.debug {
            "Actors loaded for videos: videos_count=${videoIds.size}, " +
                "links_count=${actorsByVideo.values.sumOf { actorSummaries -> actorSummaries.size }}"
        }
        return sortedActorsByVideo
    }

    private fun details(actor: ActorEntity): ActorDetails {
        val ids = actorVideos.findAllByIdActorId(actor.id).map { it.id.videoId }
        val films = findVideosByIds(ids)
        return ActorDetails(
            id = actor.id,
            fullName = actor.fullName,
            birthInfo = ActorBirthInfo(
                year = actor.birthYear,
                date = actor.birthDate,
                country = actor.birthCountry,
                city = actor.birthCity,
            ),
            biography = actor.biography,
            avatarUrl = actor.avatarUrl,
            createdAt = actor.createdAt,
            updatedAt = actor.updatedAt,
            filmography = ActorFilmography.from(
                films,
                startedYear = actor.filmographyStartedYear,
                endedYear = actor.filmographyEndedYear,
            ),
        )
    }

    private fun syncVideos(actorId: UUID, videoIds: List<UUID>) {
        val uniqueIds = videoIds.distinct()
        require(uniqueIds.size <= MAX_VIDEOS_PER_ACTOR) {
            "An actor can have at most $MAX_VIDEOS_PER_ACTOR videos"
        }
        val existingIds = findVideosByIds(uniqueIds).map { video -> video.id }.toSet()
        require(existingIds.size == uniqueIds.size) {
            "One or more videos were not found"
        }
        actorVideos.deleteAllByIdActorId(actorId)
        actorVideos.saveAll(
            uniqueIds.map { videoId ->
                ActorVideoEntity(
                    id = ActorVideoId(
                        actorId = actorId,
                        videoId = videoId,
                    )
                )
            }
        )
    }

    private fun validateListInput(input: ActorListInput): String? {
        require(input.page >= MIN_PAGE && input.size in MIN_PAGE_SIZE..MAX_PAGE_SIZE) {
            "Page must be non-negative and size must be between 1 and 100"
        }
        val normalizedQuery = normalizeQuery(input.query)
        require(normalizedQuery == null || normalizedQuery.length <= MAX_QUERY_LENGTH) {
            "Search query is too long"
        }
        require(
            input.bornAfter == null || input.bornBefore == null || !input.bornAfter.isAfter(input.bornBefore)
        ) {
            "Birth date range is invalid"
        }
        return normalizedQuery
    }

    private fun findActors(input: ActorListInput, normalizedQuery: String?, pageable: PageRequest) =
        when {
            input.bornAfter != null || input.bornBefore != null -> {
                actors.filterByNameAndBirthDate(
                    query = normalizedQuery.orEmpty(),
                    bornAfter = input.bornAfter?.toString().orEmpty(),
                    bornBefore = input.bornBefore?.toString().orEmpty(),
                    pageable = pageable,
                )
            }

            normalizedQuery == null -> {
                actors.findAllByOrderByFullNameAsc(pageable)
            }
            else -> {
                actors.searchByFullName(normalizedQuery, pageable)
            }
        }

    private fun findVideosByIds(videoIds: Collection<UUID>): List<VideoCatalogItem> =
        videoIds
            .distinct()
            .chunked(DEFAULT_DB_BATCH_SIZE)
            .flatMap { videoIdsBatch -> videos.findByIds(videoIdsBatch) }

    private fun normalizeQuery(query: String?): String? {
        return query
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf(String::isNotEmpty)
    }

    private companion object : Loggable() {
        const val MIN_PAGE = 0
        const val MIN_PAGE_SIZE = 1
        const val MAX_PAGE_SIZE = 100
        const val MAX_VIDEOS_PER_ACTOR = 30
        const val MAX_QUERY_LENGTH = 255
    }
}
