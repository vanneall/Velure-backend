package com.points.velurebackend.core.api.watchlater

import java.util.UUID

/** Read-only contract used by the video feature without depending on watch-later internals. */
interface WatchLaterRegistry {

    fun findContainedVideoIds(userId: UUID, videoIds: Collection<UUID>): Set<UUID>
}
