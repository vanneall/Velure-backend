package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.data.repositories.ActorDatasource
import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.actor.internal.data.repositories.ActorVideoRepository
import com.points.velurebackend.actor.internal.domain.models.*
import com.points.velurebackend.actor.internal.errors.ActorErrorCode
import com.points.velurebackend.actor.internal.errors.requireActorInput
import com.points.velurebackend.core.api.actor.ActorRegistry
import com.points.velurebackend.core.api.actor.ActorSummary
import com.points.velurebackend.core.db.DEFAULT_DB_BATCH_SIZE
import com.points.velurebackend.core.db.findAllByIdInBatches
import com.points.velurebackend.core.logging.Loggable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Service
internal class ActorService(
    private val actors: ActorRepository,
    private val actorVideos: ActorVideoRepository,
    private val actorValidator: ActorValidator,
    private val actorDatasource: ActorDatasource,
) : ActorRegistry {

    fun getActorDetailsById(id: UUID): ActorDetails {
        return actorDatasource.getActorDetails(id = id).also {
            logger.debug { "Actor details loaded: actor_id=$id" }
        }
    }

    fun getActorDetailsByIds(ids: Collection<UUID>): List<ActorDetails> =
        actorDatasource.getActorDetails(ids = ids).also { actors ->
            logger.debug { "Actors loaded by ids: requested_count=${ids.size}, result_count=${actors.size}" }
        }

    suspend fun getActorVideos(input: ActorVideoListInput): List<ActorVideoDetails> {
        val pagination = input.pagination
        val normalizedQuery = normalizedAndValidateQuery(input.query)

        val videos = withContext(Dispatchers.IO) {
            actorDatasource.findActorVideos(
                actorId = input.actorId,
                query = normalizedQuery,
                pagination = pagination,
            )
        }
        logger.debug {
            "Actor videos loaded: actor_id=${input.actorId}, limit=${pagination.limit}, offset=${pagination.offset}, " +
                    "query=${normalizedQuery.ifEmpty { "{null}" }}, result_count=${videos.size}"
        }
        return videos
    }

    fun getActorDetails(input: ActorListInput): List<ActorListItem> {
        val validatedQuery = validateListInput(input)
        val pagination = input.pagination
        return actorDatasource.getActorsDetailsByQuery(
            query = validatedQuery,
            pagination = pagination,
            bornBefore = input.bornBefore,
            bornAfter = input.bornAfter,
        ).also { items ->
            logger.debug {
                "Actors listed: limit=${pagination.limit}, offset=${pagination.offset}, " +
                        "query=${validatedQuery.ifEmpty { "{null}" } }, result_count=${items.size}"
            }
        }
    }

    fun createActor(input: ActorInput): ActorDetails {
        actorValidator.validate(input)
        actorDatasource.ensureAllVideosExist(input.filmography.videoIds)
        return actorDatasource.createActor(input).also { actorDetails ->
            logger.info { "Actor created: actor_id=${actorDetails.id}" }
        }
    }

    fun updateActor(input: ActorUpdateInput): ActorDetails {
        actorValidator.validate(input.actor)
        actorDatasource.ensureAllVideosExist(input.actor.filmography.videoIds)

        return actorDatasource.updateActor(input).also { actorDetails ->
            logger.info { "Actor updated: actor_id=${actorDetails.id}" }
        }
    }

    fun deleteActorById(id: UUID) {
        actorDatasource.deleteActorById(id)
        logger.info { "Actor deleted: actor_id=$id" }
    }

    fun deleteActorsByIds(ids: Collection<UUID>) {
        actorDatasource.deleteActorsByIds(ids = ids)
        logger.info { "Actors deleted by ids: actor_count=${ids.distinct().size}" }
    }

    @Transactional(readOnly = true)
    override fun findActors(query: String, limit: Int): List<ActorSummary> =
        actors.findActors(query, limit)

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

    private fun validateListInput(input: ActorListInput): String {
        val normalizedQuery = normalizedAndValidateQuery(input.query)

        requireActorInput(
            input.bornAfter == null ||
                    input.bornBefore == null ||
                    !input.bornAfter.isAfter(input.bornBefore),
            ActorErrorCode.INVALID_BIRTH_DATE_RANGE,
        )
        return normalizedQuery
    }

    private fun normalizedAndValidateQuery(query: String?): String {
        return query
            ?.trim()
            ?.lowercase(Locale.ROOT)
            .orEmpty()
            .also { normalizedQuery ->
                requireActorInput(normalizedQuery.length <= MAX_QUERY_LENGTH, ActorErrorCode.QUERY_TOO_LONG)
            }
    }

    private companion object : Loggable() {
        const val MAX_QUERY_LENGTH = 255
        const val MAX_VIDEO_QUERY_LENGTH = 255
    }
}
