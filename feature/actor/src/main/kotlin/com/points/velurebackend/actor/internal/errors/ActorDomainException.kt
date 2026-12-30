package com.points.velurebackend.actor.internal.errors

import com.points.velurebackend.core.api.errors.DomainException

internal sealed class ActorDomainException(
    errorCode: ActorErrorCode,
    message: String = "",
    cause: Throwable? = null,
) : DomainException(message, ActorErrorHost, errorCode, cause)

internal class ActorNotFoundException(
    message: String = ActorErrorCode.NOT_FOUND.description,
) : ActorDomainException(ActorErrorCode.NOT_FOUND, message)

internal class ActorVideoNotFoundException(
    message: String = ActorErrorCode.VIDEO_NOT_FOUND.description,
) : ActorDomainException(ActorErrorCode.VIDEO_NOT_FOUND, message)

internal data class ActorFieldError(
    val fieldName: String,
    val errorCode: ActorErrorCode,
)

internal class ActorValidationException(
    errorCode: ActorErrorCode,
    message: String = errorCode.description,
    val fieldErrors: List<ActorFieldError> = emptyList(),
) : ActorDomainException(errorCode, message)

internal fun requireActorInput(condition: Boolean, errorCode: ActorErrorCode) {
    if (!condition) throw ActorValidationException(errorCode)
}
