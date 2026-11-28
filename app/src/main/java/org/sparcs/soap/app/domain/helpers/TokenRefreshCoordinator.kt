package org.sparcs.soap.app.domain.helpers

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

internal class TokenRefreshCoordinator(private val scope: CoroutineScope) {
    private val lock = Any()
    private var refreshJob: Deferred<Unit>? = null

    suspend fun refresh(refreshTokens: suspend () -> Unit) {
        val job = synchronized(lock) {
            refreshJob?.takeUnless { it.isCompleted }
                ?: scope.async(start = CoroutineStart.LAZY) {
                    refreshTokens()
                }.also { refreshJob = it }
        }
        job.await()
    }

    /** Waits for the refresh in flight, if any, without rethrowing its failure. */
    suspend fun awaitInFlight() {
        val job = synchronized(lock) { refreshJob?.takeUnless { it.isCompleted } }
        job?.join()
    }

    fun cancel() {
        synchronized(lock) {
            refreshJob?.cancel()
            refreshJob = null
        }
    }
}
