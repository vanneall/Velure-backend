package com.points.velurebackend.core.api.errors

import com.fasterxml.jackson.annotation.JsonProperty
import java.time.OffsetDateTime

data class ErrorResponse(
    val code: String,
    val description: String,
    val details: List<ErrorDetail>,
    val timestamp: OffsetDateTime,
)

data class ErrorDetail(
    val code: String,
    val description: String,
    @get:JsonProperty("field_name") val fieldName: String,
)
