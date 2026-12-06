package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerPinchTest {

    @Test
    fun stepScaleDiscardsOutOfRangeIncrements() {
        assertEquals(1f, stepScale(1f, 0.5f), 0f)
        assertEquals(8f, stepScale(8f, 1.1f), 0f)
        assertEquals(0.8f, stepScale(1f, 0.8f), 0.0001f)
        assertEquals(0.7f, stepScale(1f, 0.7f), 0.0001f)
        assertEquals(8f, stepScale(4f, 2f), 0.0001f)
        assertEquals(4f, stepScale(4f, 0.1f), 0f)
    }

    @Test
    fun pinchDismissChromeHitsObservedAnchors() {
        assertEquals(1f, pinchDismissChrome(1f), 0.0001f)
        assertEquals(0.5f, pinchDismissChrome(0.825f), 0.0001f)
        assertEquals(0f, pinchDismissChrome(0.65f), 0.0001f)
    }
}
