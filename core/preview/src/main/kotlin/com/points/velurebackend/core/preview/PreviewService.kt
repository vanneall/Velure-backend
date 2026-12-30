package com.points.velurebackend.core.preview

import java.net.URI
import java.util.UUID

interface PreviewService {
    fun upload(id: UUID, bytes: ByteArray): String

    /** Returns null on signing failure unless [throwOnError] is set. */
    fun createUrl(objectKey: String, throwOnError: Boolean = false): URI?

    fun delete(objectKey: String)
}

class PreviewStorageException(cause: Throwable) : RuntimeException("Preview storage is unavailable", cause)
