package com.points.velurebackend.watchlater.internal.domain

internal class WatchLaterException(
    val errorCode: WatchLaterErrorCode,
    override val message: String
) : RuntimeException(message)
