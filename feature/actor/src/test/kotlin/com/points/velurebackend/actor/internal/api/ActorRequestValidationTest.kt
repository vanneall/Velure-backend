package com.points.velurebackend.actor.internal.api

import com.points.velurebackend.actor.internal.api.generated.model.ActorRequest
import jakarta.validation.Validation
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertTrue

class ActorRequestValidationTest {

    @Test
    fun `avatar URL can be validated as URI`() {
        val validator = Validation.buildDefaultValidatorFactory().validator
        val request = ActorRequest(
            fullName = "Keanu Reeves",
            birthYear = 1964,
            country = "Canada",
            biography = "Actor",
            videoIds = emptySet(),
            avatarUrl = URI.create("https://example.com/actors/keanu-reeves.jpg")
        )

        val violations = validator.validate(request)

        assertTrue(violations.isEmpty())
    }
}
