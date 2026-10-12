package com.points.velurebackend.video.internal.data.configuration

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("video.probe")
internal data class VideoProbeProperties(
    val timeout: Duration
)
