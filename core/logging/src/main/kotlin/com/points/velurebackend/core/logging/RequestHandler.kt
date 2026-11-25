package com.points.velurebackend.core.logging

import org.springframework.http.ResponseEntity

@PublishedApi
internal object RequestHandlerLog : Loggable()

suspend inline fun <Input: Any, Output: Any, Response: Any> handle(
    map: () -> Input,
    process: suspend (Input) -> Output,
    respond: (Output) -> ResponseEntity<Response>,
): ResponseEntity<Response> {
    val input = try {
        map()
    } catch (exception: Exception) {
        RequestHandlerLog.logger.error(exception) { "Request handling failed: stage=map" }
        throw exception
    }

    val output = try {
        process(input)
    } catch (exception: Exception) {
        RequestHandlerLog.logger.error(exception) { "Request handling failed: stage=process" }
        throw exception
    }

    return try {
        respond(output)
    } catch (exception: Exception) {
        RequestHandlerLog.logger.error(exception) { "Request handling failed: stage=respond" }
        throw exception
    }
}

suspend inline fun <Output: Any, Response: Any> handle(
    process: suspend () -> Output,
    respond: (Output) -> ResponseEntity<Response>,
): ResponseEntity<Response> = handle(
    map = { Unit },
    process = { process() },
    respond = respond,
)
