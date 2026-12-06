package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerSettleTest {

    @Test
    fun decelerateIsQuadraticEaseOut() {
        assertEquals(0f, decelerate(0f), 0f)
        assertEquals(1f, decelerate(1f), 0f)
        assertEquals(0.75f, decelerate(0.5f), 0.0001f)
    }

    @Test
    fun bezierControlPointsMatchObservedCurves() {
        assertEquals(0.042f, FastSettleBezier.x1, 0f)
        assertEquals(0.194f, FastSettleBezier.y1, 0f)
        assertEquals(0.282f, FastSettleBezier.x2, 0f)
        assertEquals(1f, FastSettleBezier.y2, 0f)
        assertEquals(0.402f, SlowSettleBezier.x1, 0f)
        assertEquals(0.003f, SlowSettleBezier.y1, 0f)
        assertEquals(0.198f, SlowSettleBezier.x2, 0f)
        assertEquals(0.998f, SlowSettleBezier.y2, 0f)
    }

    @Test
    fun equalityAtThresholdUsesSlowSettle() {
        assertFalse(useFastSettle(450f, 450f))
        assertFalse(useFastSettle(-450f, 450f))
        assertTrue(useFastSettle(451f, 450f))
        assertTrue(useFastSettle(-451f, 450f))
        assertEquals(SlowSettleBezier, settleBezier(450f, 450f))
        assertEquals(FastSettleBezier, settleBezier(451f, 450f))
    }

    @Test
    fun dismissVelocityContinuesTowardTheCell() {
        assertEquals(0f, dismissProgressVelocity(0f, 60f), 0.0001f)
        assertEquals(-2f, dismissProgressVelocity(120f, 60f), 0.0001f)
        assertEquals(-2f, dismissProgressVelocity(-120f, 60f), 0.0001f)
        assertEquals(0f, dismissProgressVelocity(120f, 0f), 0.0001f)
    }

    @Test
    fun settleFlightStartsOnTheFingerAndKeepsSpeed() {
        val linear: (Float) -> Float = { it }
        assertEquals(1f, settleFlightProgress(1f, 0f, 150, linear, 0f), 0.0001f)
        val earlyStill = settleFlightProgress(1f, 15f, 150, linear, 0f)
        val earlyFast = settleFlightProgress(1f, 15f, 150, linear, -8f)
        assertTrue(earlyFast < earlyStill)
        assertEquals(0f, settleFlightProgress(1f, 150f, 150, linear, -8f), 0.0001f)
        assertEquals(0f, settleFlightProgress(1f, 200f, 150, linear, -8f), 0.0001f)
    }

    @Test
    fun closeLandingIsFrozenAtCommit() {
        val live = ViewerRect(10f, 20f, 110f, 120f)
        val open = ViewerRect(200f, 300f, 300f, 400f)
        val moved = ViewerRect(400f, 500f, 500f, 600f)
        val frozen = freezeCloseLanding(live, open)
        assertSame(live, frozen)
        // Mid-flight grid motion must not replace the captured landing.
        assertSame(frozen, freezeCloseLanding(frozen, moved))
        assertSame(open, freezeCloseLanding(null, open))
        assertSame(open, freezeCloseLanding(ViewerRect.Zero, open))
        assertNull(freezeCloseLanding(null, null))
    }
}
