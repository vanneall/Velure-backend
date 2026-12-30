package com.points.velurebackend.core.api.errors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ErrorCodeFactoryTest {

    private object VideoHost : ErrorHost {
        override val name = "VIDEO"
    }

    private enum class VideoCode : ErrorCode {
        NOT_FOUND
    }

    @Test
    fun `factory combines host and reason independently of exception message`() {
        val cause = IllegalStateException()
        val exception = DomainException("Video was not found", VideoHost, VideoCode.NOT_FOUND, cause)

        assertEquals("Video was not found", exception.message)
        assertSame(cause, exception.cause)
        assertEquals("VIDEO.NOT_FOUND", ErrorCodeFactory.create(exception.errorHost, exception.errorCode))
    }
}
