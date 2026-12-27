package io.github.tobipeterg.brushcompanion.ha

import kotlinx.coroutines.CancellationException

/**
 * Like [runCatching] but rethrows [CancellationException] so cancelling a
 * scope is not silently converted into a failed Result.
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
