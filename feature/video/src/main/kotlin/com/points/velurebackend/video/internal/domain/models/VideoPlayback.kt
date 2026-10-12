package com.points.velurebackend.video.internal.domain.models

import java.net.URI
import java.time.Instant

internal enum class VideoPlaybackType {
    HLS,
    MP4
}

internal data class VideoPlayback(
    val type: VideoPlaybackType,
    val url: URI?,
    val playlist: String?,
    val expiresAt: Instant
)
