package com.points.velurebackend.actor.internal.data.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "actors")
internal class ActorEntity(
    @Id var id: UUID = UUID.randomUUID(),
    @Column(name = "full_name", nullable = false, length = 255) var fullName: String = "",
    @Column(name = "birth_year", nullable = false) var birthYear: Int = 1900,
    @Column(name = "birth_date") var birthDate: LocalDate? = null,
    @Column(name = "birth_country", length = 100) var birthCountry: String? = null,
    @Column(name = "birth_city", length = 100) var birthCity: String? = null,
    @Column(name = "filmography_started_year") var filmographyStartedYear: Int? = null,
    @Column(name = "filmography_ended_year") var filmographyEndedYear: Int? = null,
    @Column(name = "biography", nullable = false, length = 5000) var biography: String = "",
    @Column(name = "avatar_url", length = 2048) var avatarUrl: String? = null,
    @Column(name = "created_at", nullable = false, updatable = false) var createdAt: Instant = Instant.now(),
    @Column(name = "updated_at", nullable = false) var updatedAt: Instant = Instant.now()
)
