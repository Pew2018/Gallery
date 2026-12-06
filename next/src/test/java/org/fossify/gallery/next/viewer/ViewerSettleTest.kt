package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
