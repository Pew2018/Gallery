package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.isComfortablyVisible
import org.fossify.gallery.next.viewer.ViewerRect
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The close path decides whether to move the grid from these numbers, so they are pinned
 * here rather than only being observed on a device (D066).
 */
class VisibleFractionTest {

    private val viewport = ViewerRect(0f, 100f, 1000f, 2000f)

    private fun assertClose(expected: Float, actual: Float) {
        assertEquals(expected.toDouble(), actual.toDouble(), 0.001)
    }

    @Test
    fun fullyVisibleCellIsOne() {
        val cell = ViewerRect(20f, 300f, 320f, 600f)
        assertClose(1f, visibleFractionOf(cell, viewport))
    }

    @Test
    fun halfOffTheBottomIsHalf() {
        // 1700..2300 with the viewport ending at 2000.
        val cell = ViewerRect(20f, 1700f, 320f, 2300f)
        assertClose(0.5f, visibleFractionOf(cell, viewport))
    }

    @Test
    fun halfOffTheTopIsHalf() {
        // -100..300 with the viewport starting at 100.
        val cell = ViewerRect(20f, -100f, 320f, 300f)
        assertClose(0.5f, visibleFractionOf(cell, viewport))
    }

    @Test
    fun offscreenAndDegenerateCellsAreZero() {
        assertClose(0f, visibleFractionOf(ViewerRect(20f, -400f, 320f, -100f), viewport))
        assertClose(0f, visibleFractionOf(ViewerRect(20f, 2100f, 320f, 2400f), viewport))
        assertClose(0f, visibleFractionOf(ViewerRect(20f, 300f, 20f, 600f), viewport))
        assertClose(0f, visibleFractionOf(ViewerRect(20f, 300f, 320f, 600f), ViewerRect.Zero))
    }

    @Test
    fun theFloatingBarTakesVisibilityAway() {
        // A cell whose last fifth sits under the floating navigation bar: on screen, but
        // not readable, and therefore not "comfortably visible".
        val cell = ViewerRect(20f, 1600f, 320f, 1900f)
        val withBar = ViewerRect(0f, 100f, 1000f, 1810f)
        assertClose(0.7f, visibleFractionOf(cell, withBar))
        assertEquals(false, isComfortablyVisible(visibleFractionOf(cell, withBar)))
        assertEquals(true, isComfortablyVisible(visibleFractionOf(cell, viewport)))
        assertClose(1f, visibleFractionOf(cell, viewport))
    }

    @Test
    fun wideCellPartiallyOutsideKeepsItsHeight() {
        val cell = ViewerRect(-100f, 300f, 400f, 600f)
        // 400 of 500 px wide, full height.
        assertClose(0.8f, visibleFractionOf(cell, viewport))
    }
}
