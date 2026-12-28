package com.points.velurebackend.actor.internal.domain.services

import com.points.velurebackend.actor.internal.data.repositories.ActorDatasource
import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.actor.internal.data.repositories.ActorVideoRepository
import com.points.velurebackend.actor.internal.domain.models.*
import com.points.velurebackend.core.api.actor.ActorRegistry
import com.points.velurebackend.core.api.actor.ActorSummary
import com.points.velurebackend.core.api.errors.requireValidInput
import com.points.velurebackend.core.db.DEFAULT_DB_BATCH_SIZE
import com.points.velurebackend.core.db.findAllByIdInBatches
import com.points.velurebackend.core.logging.Loggable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.data.domain.PageRequest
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
        validatePageableBorders(input.offset, input.limit)
        val normalizedQuery = normalizedAndValidateQuery(input.query)

        val videos = withContext(Dispatchers.IO) {
            actorDatasource.findActorVideos(
                actorId = input.actorId,
                query = normalizedQuery,
                limit = input.limit,
                offset = input.offset,
            )
        }
        logger.debug {
            "Actor videos loaded: actor_id=${input.actorId}, limit=${input.limit}, offset=${input.offset}, " +
                    "query=${normalizedQuery.ifEmpty { "{null}" }}, result_count=${videos.size}"
        }
        return videos
    }

    fun getActorDetails(input: ActorListInput): List<ActorListItem> {
        val validatedQuery = validateListInput(input)
        val pageable = PageRequest.of(input.page, input.size)
        return actorDatasource.getActorsDetailsByQuery(
            query = validatedQuery,
            pageable = pageable,
            bornBefore = input.bornBefore,
            bornAfter = input.bornAfter,
        ).also { items ->
            logger.debug {
                "Actors listed: page=${input.page}, size=${input.size}, " +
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
        validatePageableBorders(input.page, input.size)
        val normalizedQuery = normalizedAndValidateQuery(input.query)

        requireValidInput(
            input.bornAfter == null ||
                    input.bornBefore == null ||
                    !input.bornAfter.isAfter(input.bornBefore)
        ) {
            "Birth date range is invalid"
        }
        return normalizedQuery
    }

    private fun validatePageableBorders(page: Int, pageSize: Int) {
        requireValidInput(page >= MIN_PAGE && pageSize in MIN_PAGE_SIZE..MAX_PAGE_SIZE) {
            "Page must be non-negative and size must be between $MIN_PAGE_SIZE and $MAX_PAGE_SIZE"
        }
    }

    private fun normalizedAndValidateQuery(query: String?): String {
        return query
            ?.trim()
            ?.lowercase(Locale.ROOT)
            .orEmpty()
            .also { normalizedQuery ->
                requireValidInput(normalizedQuery.length <= MAX_QUERY_LENGTH) {
                    "Search query is too long"
                }
            }
    }

    private companion object : Loggable() {
        const val MIN_PAGE = 0
        const val MIN_PAGE_SIZE = 1
        const val MAX_PAGE_SIZE = 100
        const val MAX_QUERY_LENGTH = 255
        const val MAX_VIDEO_QUERY_LENGTH = 255
        const val MIN_ACTOR_VIDEO_LIMIT = 1
        const val MAX_ACTOR_VIDEO_LIMIT = 100
        const val MIN_OFFSET = 0
    }
}
