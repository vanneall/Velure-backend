package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.api.extensions.toInput
import com.points.velurebackend.actor.internal.api.generated.model.ActorListQuery
import com.points.velurebackend.actor.internal.api.generated.model.ActorRequest
import java.net.URI
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class ActorApiMappingsTest {

    @Test
    fun `actor request is mapped to input`() {
        val firstVideoId = UUID.randomUUID()
        val secondVideoId = UUID.randomUUID()
        val request = ActorRequest(
            fullName = "Keanu Reeves",
            birthYear = 1964,
            country = "Canada",
            biography = "Actor",
            videoIds = linkedSetOf(firstVideoId, secondVideoId),
            birthDate = LocalDate.of(1964, 9, 2),
            avatarUrl = URI.create("https://example.com/avatar.jpg"),
        )

        val input = request.toInput()

        assertEquals(request.fullName, input.fullName)
        assertEquals(request.birthYear, input.birthYear)
        assertEquals(request.country, input.country)
        assertEquals(request.biography, input.biography)
        assertEquals(request.videoIds.toList(), input.videoIds)
        assertEquals(request.birthDate, input.birthDate)
        assertEquals(request.avatarUrl.toString(), input.avatarUrl)
    }

    @Test
    fun `actor list query is mapped to input`() {
        val query = ActorListQuery(
            page = 2,
            propertySize = 25,
            query = "Keanu",
            bornAfter = LocalDate.of(1960, 1, 1),
            bornBefore = LocalDate.of(1970, 1, 1),
        )

        val input = query.toInput()

        assertEquals(query.page, input.page)
        assertEquals(query.propertySize, input.size)
        assertEquals(query.query, input.query)
        assertEquals(query.bornAfter, input.bornAfter)
        assertEquals(query.bornBefore, input.bornBefore)
    }
}
