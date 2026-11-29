package com.points.velurebackend.user.internal.data

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import java.time.Duration

@Configuration
@EnableConfigurationProperties(ProfileImageStorageProperties::class)
internal class ProfileImageStorageConfiguration

@ConfigurationProperties("video.storage")
internal data class ProfileImageStorageProperties(
    val bucket: String,
    val playbackUrlTtl: Duration
)
