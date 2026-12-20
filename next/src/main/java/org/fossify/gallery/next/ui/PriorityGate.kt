package org.fossify.gallery.next.ui

import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * A counting gate that lets urgent work jump ahead of queued background work.
 *
 * The viewer decodes the page on screen ("urgent") and its two neighbours
 * (background). A plain FIFO semaphore let a queue of neighbour decodes make the
 * page the user is actually looking at wait, and a page that left the viewport
 * only dropped out once its turn came. Here:
 *
 * - urgent callers take the next free permit and are served before background waiters;
 * - waiting is cancellable, and a cancelled waiter is removed from the queue;
 * - a permit handed to a waiter that is cancelled at the same moment is returned
 *   instead of leaking.
 *
 * Callers still own their work; a decode that has already started cannot be
 * interrupted, but it can stop being followed by more background work and can
 * decline to publish its result.
 */
internal class PriorityGate(permits: Int) {
    init {
        require(permits > 0) { "permits must be positive" }
    }

    private val lock = Any()
    private var available = permits
    private val waiters = ArrayDeque<Waiter>()

    private class Waiter(
        val urgent: Boolean,
        val continuation: CancellableContinuation<Unit>,
    ) {
        var handedOff = false
    }

    suspend fun <T> withPermit(urgent: Boolean, block: suspend () -> T): T {
        acquire(urgent)
        return try {
            block()
        } finally {
            release()
        }
    }

    private suspend fun acquire(urgent: Boolean) {
        suspendCancellableCoroutine<Unit> { continuation ->
            val waiter = Waiter(urgent, continuation)
            val immediate = synchronized(lock) {
                if (available > 0 && (urgent || waiters.none { it.urgent })) {
                    available -= 1
                    true
                } else {
                    waiters.addLast(waiter)
                    false
                }
            }
            if (immediate) {
                continuation.resume(Unit)
            } else {
                continuation.invokeOnCancellation {
                    val wasHandedOff = synchronized(lock) {
                        if (waiter.handedOff) {
                            true
                        } else {
                            waiters.remove(waiter)
                            false
                        }
                    }
                    if (wasHandedOff) release()
                }
            }
        }
    }

    private fun release() {
        val next: Waiter? = synchronized(lock) {
            var index = waiters.indexOfFirst { it.urgent }
            if (index < 0) index = waiters.indexOfFirst { !it.urgent }
            if (index < 0) {
                available += 1
                null
            } else {
                waiters.removeAt(index).also { it.handedOff = true }
            }
        }
        next?.continuation?.resume(Unit)
    }
}
