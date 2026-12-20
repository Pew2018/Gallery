package org.fossify.gallery.next.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PriorityGateTest {

    @Test
    fun urgentJumpsAheadOfQueuedBackgroundWork() = runBlocking {
        val gate = PriorityGate(1)
        val release = CompletableDeferred<Unit>()
        val holder = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.withPermit(urgent = false) { release.await() }
        }
        val order = mutableListOf<String>()
        val background1 = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.withPermit(urgent = false) { order += "background1" }
        }
        val background2 = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.withPermit(urgent = false) { order += "background2" }
        }
        val urgent = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.withPermit(urgent = true) { order += "urgent" }
        }
        release.complete(Unit)
        holder.join()
        urgent.join()
        background1.join()
        background2.join()
        // Background work keeps its own order, but the page on screen goes first.
        assertEquals(listOf("urgent", "background1", "background2"), order)
    }

    @Test
    fun regularWaitersKeepFifoOrder() = runBlocking {
        val gate = PriorityGate(1)
        val release = CompletableDeferred<Unit>()
        val holder = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.withPermit(urgent = false) { release.await() }
        }
        val order = mutableListOf<Int>()
        val jobs = (1..4).map { index ->
            launch(start = CoroutineStart.UNDISPATCHED) {
                gate.withPermit(urgent = false) { order += index }
            }
        }
        release.complete(Unit)
        holder.join()
        jobs.forEach { it.join() }
        assertEquals(listOf(1, 2, 3, 4), order)
    }

    @Test
    fun aCancelledWaiterNeverStartsAndDoesNotLeakItsPlace() = runBlocking {
        val gate = PriorityGate(1)
        val release = CompletableDeferred<Unit>()
        val holder = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.withPermit(urgent = false) { release.await() }
        }
        var cancelledRan = false
        val queued = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.withPermit(urgent = false) { cancelledRan = true }
        }
        queued.cancelAndJoin()
        release.complete(Unit)
        holder.join()
        var acquired = false
        withTimeout(1_000) {
            gate.withPermit(urgent = true) { acquired = true }
        }
        assertTrue(acquired)
        assertEquals(false, cancelledRan)
    }

    @Test
    fun neverRunsMoreThanItsPermitCountAtOnce() = runBlocking {
        val gate = PriorityGate(2)
        var active = 0
        var peak = 0
        val jobs = (1..8).map { index ->
            launch {
                gate.withPermit(urgent = index % 3 == 0) {
                    active += 1
                    if (active > peak) peak = active
                    delay(5)
                    active -= 1
                }
            }
        }
        jobs.forEach { it.join() }
        assertEquals(2, peak)
        assertEquals(0, active)
    }

    @Test
    fun cancellingTheHolderWhileItRunsReleasesExactlyOnePermit() = runBlocking {
        val gate = PriorityGate(1)
        val entered = CompletableDeferred<Unit>()
        val hold = CompletableDeferred<Unit>()
        val holder = launch {
            gate.withPermit(urgent = false) {
                entered.complete(Unit)
                hold.await()
            }
        }
        entered.await()
        holder.cancel()
        hold.complete(Unit)
        holder.join()

        var active = 0
        var peak = 0
        val probeHold = CompletableDeferred<Unit>()
        val probes = (1..2).map {
            launch {
                gate.withPermit(urgent = true) {
                    active += 1
                    if (active > peak) peak = active
                    probeHold.await()
                    active -= 1
                }
            }
        }
        // Give both probes a chance to enter if a permit leaked.
        delay(20)
        assertEquals(1, peak)
        probeHold.complete(Unit)
        probes.forEach { it.join() }
    }
}
