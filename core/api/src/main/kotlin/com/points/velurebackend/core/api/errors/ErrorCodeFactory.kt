package com.points.velurebackend.core.api.errors

object ErrorCodeFactory {
    fun create(errorHost: ErrorHost, errorCode: ErrorCode): String =
        "${errorHost.name}.${errorCode.name}"
}
