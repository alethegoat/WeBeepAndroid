package it.polimi.webeep.util.fakes

import it.polimi.webeep.core.session.SessionDataCleaner
import kotlinx.coroutines.CompletableDeferred

class FakeSessionDataCleaner : SessionDataCleaner {
    var wipeCount = 0
    var maxConcurrent = 0
    var failure: Throwable? = null

    /** Runs at the start of every [wipe], to observe what had happened by then. */
    var onWipe: () -> Unit = {}

    /** When set, [wipe] suspends until it completes, to hold the logout mutex. */
    var gate: CompletableDeferred<Unit>? = null
    private var running = 0

    override suspend fun wipe() {
        wipeCount++
        onWipe()
        running++
        maxConcurrent = maxOf(maxConcurrent, running)
        try {
            gate?.await()
            failure?.let { throw it }
        } finally {
            running--
        }
    }
}
