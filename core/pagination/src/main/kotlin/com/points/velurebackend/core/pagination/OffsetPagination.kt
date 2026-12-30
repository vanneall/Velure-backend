package com.points.velurebackend.core.pagination

import com.points.velurebackend.core.logging.Loggable

@ConsistentCopyVisibility
data class OffsetPagination private constructor(
    val limit: Int,
    val offset: Int,
) {
    companion object : Loggable() {

        fun build(
            limit: Int?,
            offset: Int?,
            maxLimit: Int = 100,
            maxOffset: Int = Int.MAX_VALUE,
        ): OffsetPagination {
            val normalizedLimit = (limit ?: 20).coerceIn(1, maxLimit)
            val normalizedOffset = (offset ?: 0).coerceIn(0, maxOffset)

            if (limit != normalizedLimit || offset != normalizedOffset) {
                logger.debug {
                    "Pagination adjusted: limit=$limit -> $normalizedLimit, offset=$offset -> $normalizedOffset"
                }
            }

            return OffsetPagination(normalizedLimit, normalizedOffset)
        }
    }
}
