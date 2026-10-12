package com.points.velurebackend.video.internal.domain.models

import java.net.URI
import java.time.Instant

internal data class PresignedUrl(
    val url: URI,
    val expiresAt: Instant
)
