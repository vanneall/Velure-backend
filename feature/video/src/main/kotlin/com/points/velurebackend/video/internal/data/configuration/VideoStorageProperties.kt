package com.points.velurebackend.video.internal.data.configuration

import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI
import java.time.Duration

@ConfigurationProperties("video.storage")
internal data class VideoStorageProperties(
    val endpoint: URI,
    val region: String,
    val bucket: String,
    val accessKey: String = "",
    val secretKey: String = "",
    val uploadUrlTtl: Duration,
    val playbackUrlTtl: Duration
)
