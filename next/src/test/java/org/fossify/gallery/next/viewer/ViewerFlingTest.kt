package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerFlingTest {

    @Test
    fun durationAndDistanceScaleWithSpeed() {
        assertEquals(125f, flingDurationMs(500f), 0.0001f)
        assertEquals(125f, flingDistancePx(500f), 0.0001f)
        assertEquals(250f, flingDurationMs(1000f), 0.0001f)
        assertEquals(250f, flingDistancePx(1000f), 0.0001f)
        assertEquals(500f, flingDurationMs(2000f), 0.0001f)
        assertEquals(500f, flingDistancePx(2000f), 0.0001f)
        assertEquals(1000f, flingDurationMs(4000f), 0.0001f)
        assertEquals(1000f, flingDistancePx(4000f), 0.0001f)
    }

    @Test
    fun zeroVelocityIsZero() {
        assertEquals(0f, flingDurationMs(0f), 0f)
        assertEquals(0f, flingDistancePx(0f), 0f)
        assertEquals(flingDurationMs(2000f), flingDurationMs(-2000f), 0f)
    }
}
