package org.fossify.gallery.fragments

import android.app.Application
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.FragmentActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Covers the press that arrives while its page has no frame to move yet. Dropping it made
 * the viewer log `viewer_return_gesture_unavailable` for a drag the finger had already
 * started; it must be kept and continue from its own displacement instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class ViewerDismissHoldTest {
    private class Host : FragmentActivity(), ViewPagerFragment.FragmentListener {
        var rendererReady = false
        var settled: Boolean? = null
        val progressEvents = ArrayList<Float>()
        override fun fragmentClicked() {}
        override fun videoEnded() = true
        override fun goToPrevItem() {}
        override fun goToNextItem() {}
        override fun launchViewVideoIntent(path: String) {}
        override fun isSlideShowActive() = false
        override fun isFullScreen() = false
        override fun mediaDismissProgress(progress: Float, deltaX: Float, deltaY: Float): Boolean {
            if (!rendererReady) return false
            progressEvents += progress
            return true
        }
        override fun mediaDismissSettled(dismiss: Boolean) {
            settled = dismiss
        }
    }

    class Page : ViewPagerFragment() {
        var defersStart = false
        override fun fullscreenToggled(isFullscreen: Boolean) {}
        override fun canDeferDismissStart() = defersStart
        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
            FrameLayout(requireContext())
        fun touch(view: View, event: MotionEvent) = handleMediaDismissTouch(view, event) { true }
        fun resume() = resumeHeldDismissGesture()
    }

    private val downTime = 1_000L

    private fun event(action: Int, y: Float, time: Long) =
        MotionEvent.obtain(downTime, time, action, 100f, y, 0)

    private fun pageOf(host: Host, defersStart: Boolean): Page {
        val page = Page().apply { this.defersStart = defersStart; listener = host }
        host.supportFragmentManager.beginTransaction().add(android.R.id.content, page, "page").commitNow()
        return page
    }

    @Test fun pressWithoutAFrameIsHeldAndContinuedFromItsDisplacement() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val page = pageOf(host, defersStart = true)
            val view = FrameLayout(host)

            assertFalse(page.touch(view, event(MotionEvent.ACTION_DOWN, 10f, downTime + 10)))
            // The renderer is not ready yet: the press is kept, not cancelled.
            assertTrue(page.touch(view, event(MotionEvent.ACTION_MOVE, 410f, downTime + 20)))
            assertTrue(host.progressEvents.isEmpty())
            assertTrue(page.touch(view, event(MotionEvent.ACTION_MOVE, 420f, downTime + 30)))
            assertTrue(host.progressEvents.isEmpty())

            host.rendererReady = true
            assertTrue(page.resume())

            assertEquals(1, host.progressEvents.size)
            assertTrue(host.progressEvents.single() > 0f)
            page.touch(view, event(MotionEvent.ACTION_UP, 420f, downTime + 40))
            assertEquals(true, host.settled)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun pressWithoutAFrameIsDroppedWhenThePageCannotDefer() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val page = pageOf(host, defersStart = false)
            val view = FrameLayout(host)

            page.touch(view, event(MotionEvent.ACTION_DOWN, 10f, downTime + 10))
            assertFalse(page.touch(view, event(MotionEvent.ACTION_MOVE, 410f, downTime + 20)))

            host.rendererReady = true
            assertFalse(page.resume())
            assertTrue(host.progressEvents.isEmpty())
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
