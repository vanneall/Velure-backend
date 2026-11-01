package com.points.velurebackend.actor.internal.domain

import com.points.velurebackend.actor.internal.data.repositories.ActorRepository
import com.points.velurebackend.actor.internal.data.repositories.ActorVideoRepository
import com.points.velurebackend.actor.internal.domain.models.ActorListInput
import com.points.velurebackend.actor.internal.domain.services.ActorService
import com.points.velurebackend.actor.internal.domain.services.ActorValidator
import com.points.velurebackend.core.uuid.UuidGenerator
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
        val service = ActorService(
            actors, mock<ActorVideoRepository>(), mock<VideoCatalog>(), ActorValidator(), UuidGenerator()
        )
        val pageable = PageRequest.of(0, 12)
        whenever(actors.searchByFullName("кеяну", pageable))
            .thenReturn(SliceImpl(emptyList()))

        assertTrue(
            service.list(
                ActorListInput(
                    page = 0,
                    size = 12,
                    query = "  Кеяну  ",
                )
            ).isEmpty()
        )

        verify(actors).searchByFullName("кеяну", pageable)
    }

    @Test
    fun `search combines name with birth date range`() {
        val actors = mock<ActorRepository>()
        val service = ActorService(
            actors, mock<ActorVideoRepository>(), mock<VideoCatalog>(), ActorValidator(), UuidGenerator()
        )
        val pageable = PageRequest.of(0, 12)
        whenever(
            actors.filterByNameAndBirthDate(
                query = "кеяну",
                bornAfter = "1960-01-01",
                bornBefore = "1970-12-31",
                pageable = pageable,
            )
        )
            .thenReturn(SliceImpl(emptyList()))

        assertTrue(
            service.list(
                ActorListInput(
                    page = 0,
                    size = 12,
                    query = "Кеяну",
                    bornAfter = LocalDate.parse("1960-01-01"),
                    bornBefore = LocalDate.parse("1970-12-31"),
                )
            ).isEmpty()
        )

        verify(actors).filterByNameAndBirthDate(
            query = "кеяну",
            bornAfter = "1960-01-01",
            bornBefore = "1970-12-31",
            pageable = pageable,
        )
    }

    @Test
    fun `birth date range cannot be reversed`() {
        val service = ActorService(
            mock<ActorRepository>(), mock<ActorVideoRepository>(), mock<VideoCatalog>(), ActorValidator(),
            UuidGenerator()
        )

        assertFailsWith<IllegalArgumentException> {
            service.list(
                ActorListInput(
                    page = 0,
                    size = 12,
                    query = null,
                    bornAfter = LocalDate.parse("1970-01-01"),
                    bornBefore = LocalDate.parse("1960-12-31"),
                )
            )
        }
    }
}
