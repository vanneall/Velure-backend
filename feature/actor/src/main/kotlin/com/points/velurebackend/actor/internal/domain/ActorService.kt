package com.points.velurebackend.actor.internal.domain

import com.points.velurebackend.actor.internal.data.ActorEntity
import com.points.velurebackend.actor.internal.data.ActorRepository
import com.points.velurebackend.actor.internal.data.ActorVideoEntity
import com.points.velurebackend.actor.internal.data.ActorVideoId
import com.points.velurebackend.actor.internal.data.ActorVideoRepository
import com.points.velurebackend.core.api.actor.ActorRegistry
import com.points.velurebackend.core.api.actor.ActorSummary
import com.points.velurebackend.video.VideoCatalog
import com.points.velurebackend.video.VideoCatalogItem
import com.points.velurebackend.core.logging.Loggable
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.Year
import java.util.Locale
import java.util.UUID

@Service
internal class ActorService(
    private val actors: ActorRepository,
    private val actorVideos: ActorVideoRepository,
    private val videos: VideoCatalog
) : ActorRegistry {

    companion object : Loggable()

    @Transactional
    fun create(input: ActorInput): ActorDetails {
        val normalized = validate(input)
        val now = Instant.now()
        val actor = actors.save(ActorEntity(
            id = UUID.randomUUID(), fullName = normalized.fullName, birthYear = normalized.birthYear,
            birthDate = normalized.birthDate,
            country = normalized.country, biography = normalized.biography, avatarUrl = normalized.avatarUrl,
            createdAt = now, updatedAt = now
        ))
        syncVideos(actor.id, normalized.videoIds)
        logger.info { "Actor created: actor_id=${actor.id}, videos_count=${normalized.videoIds.size}" }
        return details(actor)
    }

    @Transactional
    fun update(id: UUID, input: ActorInput): ActorDetails {
        val actor = requireActor(id)
        val normalized = validate(input)
        actor.fullName = normalized.fullName
        actor.birthYear = normalized.birthYear
        actor.birthDate = normalized.birthDate
        actor.country = normalized.country
        actor.biography = normalized.biography
        actor.avatarUrl = normalized.avatarUrl
        actor.updatedAt = Instant.now()
        actors.save(actor)
        syncVideos(id, normalized.videoIds)
        logger.info { "Actor updated: actor_id=$id, videos_count=${normalized.videoIds.size}" }
        return details(actor)
    }

    @Transactional(readOnly = true)
    fun get(id: UUID): ActorDetails {
        val details = details(requireActor(id))
        logger.debug { "Actor details loaded: actor_id=$id, films_count=${details.films.size}" }
        return details
    }

    @Transactional(readOnly = true)
    fun list(page: Int, size: Int, query: String?, bornAfter: LocalDate? = null, bornBefore: LocalDate? = null): List<ActorListItem> {
        validatePage(page, size)
        val normalizedQuery = query?.trim()?.lowercase(Locale.ROOT)?.takeIf(String::isNotEmpty)
        if (normalizedQuery != null && normalizedQuery.length > 255) invalid("Search query is too long")
        if (bornAfter != null && bornBefore != null && bornAfter.isAfter(bornBefore)) invalid("Birth date range is invalid")
        val pageable = PageRequest.of(page, size)
        val result = when {
            bornAfter != null || bornBefore != null -> actors.filterByNameAndBirthDate(
                normalizedQuery.orEmpty(), bornAfter?.toString().orEmpty(), bornBefore?.toString().orEmpty(), pageable
            )
            normalizedQuery == null -> actors.findAllByOrderByFullNameAsc(pageable)
            else -> actors.searchByFullName(normalizedQuery, pageable)
        }
        val actors = result.content.map { ActorListItem(it, actorVideos.countByIdActorId(it.id)) }
        logger.debug {
            "Actors listed: page=$page, size=$size, query=${normalizedQuery ?: "-"}, result_count=${actors.size}"
        }
        return actors
    }

    @Transactional
    fun delete(id: UUID) {
        actors.delete(requireActor(id))
        logger.info { "Actor deleted: actor_id=$id" }
    }

    @Transactional(readOnly = true)
    override fun findByVideoIds(videoIds: Collection<UUID>): Map<UUID, List<ActorSummary>> {
        if (videoIds.isEmpty()) return emptyMap()
        val links = actorVideos.findAllByIdVideoIdIn(videoIds)
        val byId = actors.findAllById(links.map { it.id.actorId }.distinct()).associateBy { it.id }
        val actorsByVideo = links.groupBy { it.id.videoId }.mapValues { (_, videoLinks) ->
            videoLinks.mapNotNull { byId[it.id.actorId] }
                .sortedBy { it.fullName }
                .map { ActorSummary(it.id, it.fullName, it.avatarUrl) }
        }
        logger.debug { "Actors loaded for videos: videos_count=${videoIds.size}, links_count=${links.size}" }
        return actorsByVideo
    }

    private fun details(actor: ActorEntity): ActorDetails {
        val ids = actorVideos.findAllByIdActorId(actor.id).map { it.id.videoId }
        return ActorDetails(actor, videos.findByIds(ids).sortedWith(compareByDescending<VideoCatalogItem> { it.releaseYear }.thenBy { it.name }))
    }

    private fun syncVideos(actorId: UUID, videoIds: List<UUID>) {
        val uniqueIds = videoIds.distinct()
        val existingIds = videos.findByIds(uniqueIds).map { it.id }.toSet()
        if (existingIds.size != uniqueIds.size) {
            throw ActorException(ActorErrorCode.VIDEO_NOT_FOUND, "One or more videos were not found")
        }
        actorVideos.deleteAllByIdActorId(actorId)
        actorVideos.saveAll(uniqueIds.map { ActorVideoEntity(ActorVideoId(actorId, it)) })
    }

    private fun validate(input: ActorInput): ActorInput {
        val fullName = input.fullName.trim()
        val country = input.country.trim()
        val biography = input.biography.trim()
        val avatarUrl = input.avatarUrl?.trim()?.takeIf(String::isNotEmpty)
        if (fullName.isEmpty() || fullName.length > 255) invalid("Full name is invalid")
        if (country.isEmpty() || country.length > 100) invalid("Country is invalid")
        if (biography.length > 5000) invalid("Biography is too long")
        if (input.birthYear !in 1800..Year.now().value) invalid("Birth year is invalid")
        if (input.birthDate != null &&
            (input.birthDate.year != input.birthYear || input.birthDate.isAfter(LocalDate.now()))) {
            invalid("Birth date is invalid")
        }
        if (avatarUrl != null) {
            val uri = runCatching { URI(avatarUrl) }.getOrNull()
            if (avatarUrl.length > 2048 || uri?.scheme !in setOf("http", "https")) invalid("Avatar URL is invalid")
        }
        return input.copy(fullName = fullName, country = country, biography = biography, avatarUrl = avatarUrl)
    }

    private fun requireActor(id: UUID) = actors.findById(id).orElse(null)
        ?: throw ActorException(ActorErrorCode.NOT_FOUND, "Actor was not found")

    private fun validatePage(page: Int, size: Int) {
        if (page < 0 || size !in 1..100) invalid("Page must be non-negative and size must be between 1 and 100")
    }

    private fun invalid(message: String): Nothing = throw ActorException(ActorErrorCode.INVALID_REQUEST, message)
}

internal data class ActorInput(
    val fullName: String, val birthYear: Int, val country: String, val biography: String,
    val avatarUrl: String?, val videoIds: List<UUID>, val birthDate: LocalDate? = null
)
internal data class ActorDetails(val actor: ActorEntity, val films: List<VideoCatalogItem>)
internal data class ActorListItem(val actor: ActorEntity, val filmsCount: Long)
