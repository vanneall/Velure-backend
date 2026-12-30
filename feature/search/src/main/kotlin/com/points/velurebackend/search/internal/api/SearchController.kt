package com.points.velurebackend.search.internal.api

import com.points.velurebackend.core.logging.handle
import com.points.velurebackend.core.logging.runBlockingWithLoggingContext
import com.points.velurebackend.search.internal.api.extensions.toResponse
import com.points.velurebackend.search.internal.api.generated.SearchApi
import com.points.velurebackend.search.internal.api.generated.model.SearchItemResponse
import com.points.velurebackend.search.internal.domain.services.SearchService
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.RestController

@RestController
@Validated
internal class SearchController(
    private val searchService: SearchService,
) : SearchApi {

    override fun getApiV1Search(query: String): ResponseEntity<List<SearchItemResponse>> =
        runBlockingWithLoggingContext {
            handle(
                process = { searchService.search(query) },
                respond = { items -> ResponseEntity.ok(items.map { it.toResponse() }) },
            )
        }
}
