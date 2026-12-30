package com.points.velurebackend.core.pagination

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.slf4j.LoggerFactory
import kotlin.test.Test
import kotlin.test.assertEquals

class OffsetPaginationTest {
    @Test
    fun `missing parameters receive independent defaults`() {
        assertPagination(20, 0, OffsetPagination.build(null, null))
        assertPagination(20, 7, OffsetPagination.build(null, 7))
        assertPagination(10, 0, OffsetPagination.build(10, null))
    }

    @Test
    fun `values are clamped without rounding offsets to page boundaries`() {
        assertPagination(1, 0, OffsetPagination.build(Int.MIN_VALUE, -1))
        assertPagination(1, 35, OffsetPagination.build(0, 35))
        assertPagination(100, 35, OffsetPagination.build(100, 35))
        assertPagination(100, Int.MAX_VALUE, OffsetPagination.build(Int.MAX_VALUE, Int.MAX_VALUE))
    }

    @Test
    fun `custom maxima apply to supplied values and defaults`() {
        assertPagination(150, 40, OffsetPagination.build(200, 45, maxLimit = 150, maxOffset = 40))
        assertPagination(5, 0, OffsetPagination.build(null, 7, maxLimit = 5, maxOffset = 0))
    }

    @Test
    fun `debug logs only calls that change pagination`() {
        val logger = LoggerFactory.getLogger(OffsetPagination::class.java) as Logger
        val originalLevel = logger.level
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            logger.level = Level.DEBUG
            OffsetPagination.build(10, 7)
            OffsetPagination.build(null, 7)
            OffsetPagination.build(10, null)
            OffsetPagination.build(500, -3, maxLimit = 50)

            assertEquals(
                listOf(
                    "Pagination adjusted: limit=null -> 20, offset=7 -> 7",
                    "Pagination adjusted: limit=10 -> 10, offset=null -> 0",
                    "Pagination adjusted: limit=500 -> 50, offset=-3 -> 0",
                ),
                appender.list.map { it.formattedMessage },
            )
            appender.list.forEach { assertEquals(Level.DEBUG, it.level) }
        } finally {
            logger.level = originalLevel
            logger.detachAppender(appender)
            appender.stop()
        }
    }

    private fun assertPagination(limit: Int, offset: Int, actual: OffsetPagination) {
        assertEquals(limit, actual.limit)
        assertEquals(offset, actual.offset)
    }
}
