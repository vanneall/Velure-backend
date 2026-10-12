package com.points.velurebackend.video.internal.domain.preview

import java.net.URI

internal interface VideoPreviewGenerator {

    fun generate(source: URI, timestampSeconds: Long): ByteArray
}
