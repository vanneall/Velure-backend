package com.points.velurebackend.core.api.errors

import com.fasterxml.jackson.annotation.JsonProperty
import java.time.OffsetDateTime

data class ErrorResponse(
    @get:JsonProperty("code")
    val code: String,
    @get:JsonProperty("description")
    val description: String,
    @get:JsonProperty("details")
    val details: List<ErrorDetail>,
    @get:JsonProperty("timestamp")
    val timestamp: OffsetDateTime,
)

data class ErrorDetail(
    @get:JsonProperty("code")
    val code: String,
    @get:JsonProperty("description")
    val description: String,
    @get:JsonProperty("field_name")
    val fieldName: String,
)
