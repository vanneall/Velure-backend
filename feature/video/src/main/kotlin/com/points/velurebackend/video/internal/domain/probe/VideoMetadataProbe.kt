package com.points.velurebackend.video.internal.domain.probe

import java.net.URI

internal interface VideoMetadataProbe {

    fun getDurationSeconds(source: URI): Long
}
