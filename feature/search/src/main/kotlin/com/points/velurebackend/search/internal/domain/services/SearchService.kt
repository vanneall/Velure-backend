package com.points.velurebackend.search.internal.domain.services

import com.points.velurebackend.core.api.actor.ActorRegistry
import com.points.velurebackend.core.api.errors.requireValidInput
import com.points.velurebackend.core.coroutines.runCatchingSuspend
import com.points.velurebackend.core.logging.Loggable
import com.points.velurebackend.search.internal.domain.extensions.toSearchItem
import com.points.velurebackend.search.internal.domain.models.SearchItem
import com.points.velurebackend.video.VideoCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.springframework.stereotype.Service

@Service
internal class SearchService(
    private val videoCatalog: VideoCatalog,
    private val actorRegistry: ActorRegistry,
) {
    suspend fun search(query: String): List<SearchItem> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return emptyList()
        requireValidInput(normalized.length <= MAX_QUERY_LENGTH) { "Search query is too long" }

        return coroutineScope {
            val films = async {
                searchSafely("films") {
                    videoCatalog.findFilms(normalized, LIMIT_PER_TYPE)
                }
            }
            val actors = async {
                searchSafely("actors") {
                    actorRegistry.findActors(normalized, LIMIT_PER_TYPE)
                }
            }

            films.await().map { it.toSearchItem() } + actors.await().map { it.toSearchItem() }
        }
    }

    private suspend fun <T> searchSafely(
        source: String,
        block: suspend () -> List<T>,
    ): List<T> = runCatchingSuspend(Dispatchers.IO, block).getOrElse { failure ->
        logger.error(failure) { "Search failed: source=$source" }
        emptyList()
    }

    private companion object : Loggable() {
        const val MAX_QUERY_LENGTH = 255
        const val LIMIT_PER_TYPE = 6
    }
}
