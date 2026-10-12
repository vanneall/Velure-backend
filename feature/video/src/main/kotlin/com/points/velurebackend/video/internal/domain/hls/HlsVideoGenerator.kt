package com.points.velurebackend.video.internal.domain.hls

import java.net.URI
import java.nio.file.Path

internal interface HlsVideoGenerator {
    fun generate(source: URI): HlsPackage
}

internal data class HlsArtifact(
    val relativePath: String,
    val contentType: String,
    val path: Path
)

internal interface HlsPackage : AutoCloseable {
    val artifacts: List<HlsArtifact>
    val manifest: HlsArtifact
}
