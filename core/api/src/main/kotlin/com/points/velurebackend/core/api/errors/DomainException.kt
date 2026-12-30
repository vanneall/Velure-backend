package com.points.velurebackend.core.api.errors

open class DomainException(
    override val message: String,
    val errorHost: ErrorHost,
    val errorCode: ErrorCode,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
