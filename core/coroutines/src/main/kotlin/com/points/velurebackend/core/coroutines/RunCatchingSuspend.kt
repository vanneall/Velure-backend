package com.points.velurebackend.core.coroutines

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

suspend fun <T> runCatchingSuspend(
    context: CoroutineContext,
    block: suspend () -> T,
): Result<T> = try {
    Result.success(withContext(context) { block() })
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Throwable) {
    Result.failure(failure)
}
