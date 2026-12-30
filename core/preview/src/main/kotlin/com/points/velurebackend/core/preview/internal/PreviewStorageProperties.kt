package com.points.velurebackend.core.preview.internal

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("preview.storage")
internal data class PreviewStorageProperties(
    val bucket: String,
    val legacyBucket: String,
    val urlTtl: Duration,
) {
    init {
        require(bucket.isNotBlank() && legacyBucket.isNotBlank() && bucket != legacyBucket) {
            "Preview and video storage require distinct buckets"
        }
        require(urlTtl >= Duration.ofSeconds(1) && urlTtl <= Duration.ofDays(7)) {
            "Preview URL TTL must be between 1 second and 7 days"
        }
    }
}
