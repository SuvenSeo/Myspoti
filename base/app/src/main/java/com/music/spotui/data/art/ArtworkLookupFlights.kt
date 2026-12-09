package com.music.spotui.data.art

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/** Both the bridge and a sleeve can ask; one caller owns the work and others await its result. */
internal class ArtworkLookupFlights {
    private val active = ConcurrentHashMap<String, CompletableDeferred<String?>>()

    suspend fun resolve(key: String, lookup: suspend () -> String?): String? {
        val result = CompletableDeferred<String?>()
        active.putIfAbsent(key, result)?.let { return it.await() }
        try {
            return lookup().also { result.complete(it) }
        } catch (cancelled: CancellationException) {
            // The owner left this recording. Followers keep drawing the immediate fallback;
            // a later request can try again instead of retaining a cancelled flight.
            result.complete(null)
            throw cancelled
        } catch (failure: Throwable) {
            result.completeExceptionally(failure)
            throw failure
        } finally {
            active.remove(key, result)
        }
    }
}
