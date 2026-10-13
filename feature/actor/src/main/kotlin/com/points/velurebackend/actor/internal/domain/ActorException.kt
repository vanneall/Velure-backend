package com.points.velurebackend.actor.internal.domain

internal class ActorException(
    val errorCode: ActorErrorCode,
    override val message: String
) : RuntimeException(message)

internal enum class ActorErrorCode { INVALID_REQUEST, NOT_FOUND, VIDEO_NOT_FOUND }
