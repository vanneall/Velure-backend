package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.internal.domain.models.Genre
import com.points.velurebackend.video.internal.domain.repositories.GenreRepository
import com.points.velurebackend.video.internal.errors.GenreNotFoundException
import com.points.velurebackend.video.internal.errors.VideoErrorCode
import com.points.velurebackend.video.internal.errors.VideoFieldError
import com.points.velurebackend.video.internal.errors.VideoValidationException
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.dao.DataIntegrityViolationException

class GenreServiceTest {

    private val repository: GenreRepository = mock()
    private val service = GenreService(repository, VideoValidator())

    @Test
    fun `create trims and saves genre`() {
        whenever(repository.findByName("Драма")).thenReturn(null)
        whenever(repository.save(any())).thenAnswer { it.getArgument(0) }

        val result = service.create("  Драма  ")

        assertEquals("Драма", result.name)
    }

    @Test
    fun `create assigns selected videos`() {
        whenever(repository.save(any())).thenAnswer { it.getArgument(0) }

        val result = service.create("Драма", listOf(VIDEO_ID))

        verify(repository).replaceVideoIds(result.id, listOf(VIDEO_ID))
    }

    @Test
    fun `update replaces selected videos`() {
        val existing = genre("Драма")
        whenever(repository.findById(existing.id)).thenReturn(existing)
        whenever(repository.save(any())).thenAnswer { it.getArgument(0) }

        service.update(existing.id, "Драма", emptyList())

        verify(repository).replaceVideoIds(existing.id, emptyList())
    }

    @Test
    fun `rename without video ids preserves existing assignments`() {
        val existing = genre("Драма")
        whenever(repository.findById(existing.id)).thenReturn(existing)
        whenever(repository.save(any())).thenAnswer { it.getArgument(0) }

        service.update(existing.id, "Новое название")

        verify(repository, never()).replaceVideoIds(any(), any())
    }

    @Test
    fun `create rejects duplicate ignoring case`() {
        whenever(repository.findByName("драма")).thenReturn(genre("Драма"))

        val exception = assertThrows<VideoValidationException> { service.create("драма") }

        assertEquals(VideoErrorCode.INVALID_REQUEST, exception.errorCode)
    }

    @Test
    fun `delete removes genre`() {
        val genre = genre("Комедия")
        whenever(repository.findById(genre.id)).thenReturn(genre)

        service.delete(genre.id)

        verify(repository).delete(genre)
    }

    @Test
    fun `missing genre cannot be updated or removed`() {
        assertThrows<GenreNotFoundException> { service.update(VIDEO_ID, "Drama") }
        assertThrows<GenreNotFoundException> { service.delete(VIDEO_ID) }
        verify(repository, never()).save(any())
    }

    @Test
    fun `rename to another genre name fails before saving`() {
        val existing = genre("Drama")
        whenever(repository.findById(existing.id)).thenReturn(existing)
        whenever(repository.findByName("Comedy")).thenReturn(genre("Comedy").copy(id = UUID.randomUUID()))
        val error = assertThrows<VideoValidationException> { service.update(existing.id, "Comedy") }
        assertEquals(listOf(VideoFieldError("name", VideoErrorCode.GENRE_ALREADY_EXISTS)), error.fieldErrors)
        verify(repository, never()).save(any())
    }

    @Test
    fun `unrelated integrity violation is not reported as duplicate genre`() {
        val failure = DataIntegrityViolationException("database failure")
        whenever(repository.save(any())).thenThrow(failure)
        assertEquals(failure, assertThrows<DataIntegrityViolationException> { service.create("Drama") })
    }

    private fun genre(name: String) = Genre(
        id = UUID.fromString("6fd408f0-6795-4d37-a360-e3c8472729b2"),
        name = name,
        createdAt = Instant.parse("2026-10-12T10:00:00Z"),
        updatedAt = Instant.parse("2026-10-12T10:00:00Z")
    )

    private companion object {
        val VIDEO_ID: UUID = UUID.fromString("6ad408f0-6795-4d37-a360-e3c8472729b2")
    }
}
