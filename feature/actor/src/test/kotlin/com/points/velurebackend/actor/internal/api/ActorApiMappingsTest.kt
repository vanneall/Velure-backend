package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.api.extensions.toInput
import com.points.velurebackend.actor.internal.api.extensions.toUpdateInput
import com.points.velurebackend.actor.internal.api.generated.model.ActorListQuery
import com.points.velurebackend.actor.internal.api.generated.model.ActorRequest
import com.points.velurebackend.actor.internal.api.generated.model.ActorBirthInfoRequest
import com.points.velurebackend.actor.internal.api.generated.model.ActorFilmographyRequest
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
            birthInfo = ActorBirthInfoRequest(date = LocalDate.of(1964, 9, 2), country = "Canada"),
            biography = "Actor",
            filmography = ActorFilmographyRequest(
                videoIds = linkedSetOf(firstVideoId, secondVideoId),
                startedYear = 1985,
                endedYear = 2020,
            ),
            avatarUrl = URI.create("https://example.com/avatar.jpg"),
        )

        val input = request.toInput()

        assertEquals(request.fullName, input.fullName)
        assertEquals(request.birthInfo.date, input.birthInfo.date)
        assertEquals(request.birthInfo.country, input.birthInfo.country)
        assertEquals(request.birthInfo.city, input.birthInfo.city)
        assertEquals(request.biography, input.biography)
        assertEquals(request.filmography.videoIds.toList(), input.filmography.videoIds)
        assertEquals(request.filmography.startedYear, input.filmography.startedYear)
        assertEquals(request.filmography.endedYear, input.filmography.endedYear)
        assertEquals(request.avatarUrl.toString(), input.avatarUrl)

        val actorId = UUID.randomUUID()
        val updateInput = request.toUpdateInput(actorId = actorId)
        assertEquals(actorId, updateInput.id)
        assertEquals(input, updateInput.actor)
    }

    @Test
    fun `actor list query is mapped to input`() {
        val query = ActorListQuery(
            limit = 25,
            offset = 37,
            query = "Keanu",
            bornAfter = LocalDate.of(1960, 1, 1),
            bornBefore = LocalDate.of(1970, 1, 1),
        )

        val input = query.toInput()

        assertEquals(query.offset, input.pagination.offset)
        assertEquals(query.limit, input.pagination.limit)
        assertEquals(query.query, input.query)
        assertEquals(query.bornAfter, input.bornAfter)
        assertEquals(query.bornBefore, input.bornBefore)
    }
}
