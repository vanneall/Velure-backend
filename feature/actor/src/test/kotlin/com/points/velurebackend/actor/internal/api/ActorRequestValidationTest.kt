package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.api.generated.model.ActorRequest
import com.points.velurebackend.actor.internal.api.generated.model.ActorBirthInfoRequest
import com.points.velurebackend.actor.internal.api.generated.model.ActorFilmographyRequest
import jakarta.validation.Validation
import java.net.URI
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue

class ActorRequestValidationTest {

    @Test
    fun `avatar URL can be validated as URI`() {
        val validator = Validation.buildDefaultValidatorFactory().validator
        val request = ActorRequest(
            fullName = "Keanu Reeves",
            birthInfo = ActorBirthInfoRequest(date = LocalDate.of(1964, 9, 2), country = "Canada"),
            biography = "Actor",
            filmography = ActorFilmographyRequest(videoIds = emptySet()),
            avatarUrl = URI.create("https://example.com/actors/keanu-reeves.jpg")
        )

        val violations = validator.validate(request)

        assertTrue(violations.isEmpty())
    }
}
