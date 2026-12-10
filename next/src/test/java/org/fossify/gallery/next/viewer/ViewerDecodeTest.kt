package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerDecodeTest {

    @Test
    fun baseTargetFollowsTheShortEdgeWithHeadroom() {
        // 1080x2400 phone: the fit rect is at most 1080 wide, so 1620 covers a
        // light pinch without decoding the 4000px original.
        assertEquals(1620, viewerDecodeTarget(1080, 2400))
        assertEquals(1620, viewerDecodeTarget(2400, 1080))
    }

    @Test
    fun baseTargetStaysUnderThePowerOfTwoCliff() {
        // At 2048 the sampler stops halving a 4K photo and the bitmap jumps to
        // full size; the base must never ask for that.
        assertTrue(viewerDecodeTarget(1600, 2560) <= VIEWER_BASE_DECODE_MAX)
        assertTrue(viewerDecodeTarget(4000, 4000) <= VIEWER_BASE_DECODE_MAX)
    }

    @Test
    fun baseTargetHasAFloorAndAFallback() {
        assertEquals(VIEWER_BASE_DECODE_MIN, viewerDecodeTarget(320, 480))
        assertEquals(VIEWER_BASE_DECODE_FALLBACK, viewerDecodeTarget(0, 0))
        assertEquals(VIEWER_BASE_DECODE_FALLBACK, viewerDecodeTarget(-1, 900))
    }

    @Test
    fun hiResTargetFollowsTheLongEdgeAndIsCapped() {
        assertEquals(2400, viewerHiResDecodeTarget(1080, 2400))
        assertEquals(VIEWER_HIRES_DECODE_MAX, viewerHiResDecodeTarget(2160, 5000))
        assertEquals(VIEWER_HIRES_DECODE_MIN, viewerHiResDecodeTarget(200, 300))
    }

    @Test
    fun hiResIsOnlyUsedAboveTheZoomThreshold() {
        assertTrue(VIEWER_HIRES_ZOOM_SCALE > 1f)
        assertTrue(VIEWER_HIRES_ZOOM_SCALE < 2f)
    }
}
