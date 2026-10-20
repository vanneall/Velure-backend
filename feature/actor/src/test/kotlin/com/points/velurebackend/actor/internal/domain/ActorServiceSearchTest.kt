package com.points.velurebackend.actor.internal.domain

import com.points.velurebackend.actor.internal.data.ActorRepository
import com.points.velurebackend.actor.internal.data.ActorVideoRepository
import com.points.velurebackend.video.VideoCatalog
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.SliceImpl
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ActorServiceSearchTest {

    @Test
    fun `search normalizes case and delegates typo tolerant lookup to repository`() {
        val actors = mock<ActorRepository>()
        val service = ActorService(actors, mock<ActorVideoRepository>(), mock<VideoCatalog>())
        val pageable = PageRequest.of(0, 12)
        whenever(actors.searchByFullName("кеяну", pageable)).thenReturn(SliceImpl(emptyList()))

        assertTrue(service.list(0, 12, "  Кеяну  ").isEmpty())

        verify(actors).searchByFullName("кеяну", pageable)
    }

    @Test
    fun `search combines name with birth date range`() {
        val actors = mock<ActorRepository>()
        val service = ActorService(actors, mock<ActorVideoRepository>(), mock<VideoCatalog>())
        val pageable = PageRequest.of(0, 12)
        whenever(actors.filterByNameAndBirthDate("кеяну", "1960-01-01", "1970-12-31", pageable))
            .thenReturn(SliceImpl(emptyList()))

        assertTrue(service.list(0, 12, "Кеяну", LocalDate.parse("1960-01-01"), LocalDate.parse("1970-12-31")).isEmpty())

        verify(actors).filterByNameAndBirthDate("кеяну", "1960-01-01", "1970-12-31", pageable)
    }

    @Test
    fun `birth date range cannot be reversed`() {
        val service = ActorService(mock<ActorRepository>(), mock<ActorVideoRepository>(), mock<VideoCatalog>())

        assertFailsWith<ActorException> {
            service.list(0, 12, null, LocalDate.parse("1970-01-01"), LocalDate.parse("1960-12-31"))
        }
    }
}
