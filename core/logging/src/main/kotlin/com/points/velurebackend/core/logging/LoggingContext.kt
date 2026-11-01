package com.points.velurebackend.core.logging

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import org.slf4j.MDC

fun <T> runBlockingWithLoggingContext(
    values: Map<String, Any?> = emptyMap(),
    block: suspend () -> T
): T = runBlocking {
    val previousValues = values.keys.associateWith(MDC::get)

    values.forEach { (key, value) ->
        if (value != null) {
            MDC.put(key, value.toString())
        }
    }

    try {
        withMDCContext {
            block()
        }
    } finally {
        previousValues.forEach { (key, previousValue) ->
            if (previousValue == null) {
                MDC.remove(key)
            } else {
                MDC.put(key, previousValue)
            }
        }
    }
}

suspend fun <T> withMDCContext(block: suspend () -> T): T = withContext(MDCContext()) {
    block()
}
