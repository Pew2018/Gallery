package org.fossify.gallery.adapters

import android.app.Application
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.FragmentActivity
import org.fossify.gallery.fragments.ViewPagerFragment
import org.fossify.gallery.helpers.MEDIUM
import org.fossify.gallery.helpers.SHOULD_INIT_FRAGMENT
import org.fossify.gallery.helpers.ViewerDeletionNavigationPolicy
import org.fossify.gallery.models.Medium
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class MyPagerAdapterLifecycleTest {
    private class Host : FragmentActivity(), ViewerPagerHost {
        var allowedPaths: Set<String>? = null
        override fun mayLoadFavoritePath(path: String) = allowedPaths?.contains(path) ?: true
        override fun fragmentClicked() {}
        override fun videoEnded() = true
        override fun goToPrevItem() {}
        override fun goToNextItem() {}
        override fun launchViewVideoIntent(path: String) {}
        override fun isSlideShowActive() = false
        override fun isFullScreen() = false
    }

    class ProbeFragment : ViewPagerFragment() {
        var listenerReadyAtViewCreation = false
        var reloadCount = 0
        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
            listenerReadyAtViewCreation = listener != null
            return FrameLayout(requireContext())
        }
        override fun reloadContent() {
            reloadCount++
        }
        override fun fullscreenToggled(isFullscreen: Boolean) {}
    }

    private fun medium(modified: Long, name: String = "a.jpg") =
        Medium(null, name, "/gallery/$name", "/gallery", modified, 20L, 100L, 1, 0, false, 0L, 0L)

    @Test fun listenerIsBoundBeforeSynchronousViewCreationAndMetadataUpdateReusesFragment() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, listOf(medium(10L)), fragmentFactory = { ProbeFragment() })

            val first = adapter.instantiateItem(container, 0) as ProbeFragment
            assertTrue(first.listenerReadyAtViewCreation)
            assertSame(host, first.listener)

            val updated = medium(10L).apply { id = 81L; taken = 123L; isFavorite = true }
            adapter.updateMedia(listOf(updated))
            assertEquals(0, adapter.getItemPosition(first))
            val reused = adapter.instantiateItem(container, 0)
            assertSame(first, reused)
            val merged = first.arguments?.getSerializable(MEDIUM) as Medium
            assertEquals(81L, merged.id)
            assertEquals(123L, merged.taken)
            assertTrue(merged.isFavorite)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun largeCatalogUpgradeRetainsCurrentFragmentWithUnknownMetadata() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val all = (0 until 13001).map { medium(0L, "$it.jpg").copy(size = 0L, mediaStoreId = 0L) }
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, all.subList(498, 503), fragmentFactory = { ProbeFragment() })
            val selected = adapter.instantiateItem(container, 2) as ProbeFragment
            adapter.updateMedia(all)
            assertEquals(500, adapter.getItemPosition(selected))
            assertSame(selected, adapter.instantiateItem(container, 500))
            assertTrue(selected.isAdded)
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun knownContentChangeReDecodesTheSameFragmentInPlace() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val items = (0 until 3).map { medium(10L, "${'a' + it}.jpg") }
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, items, fragmentFactory = { ProbeFragment() })
            val pages = items.indices.map { adapter.instantiateItem(container, it) as ProbeFragment }

            // The same paths, but the scan disagrees about the middle file's content facts.
            val refreshed = listOf(items[0], items[1].copy(modified = 11L), items[2])
            assertTrue(adapter.updateMedia(refreshed))
            assertTrue(adapter.lastPublicationRetainedPages)

            assertEquals(1, adapter.getItemPosition(pages[1]))
            assertEquals(1, pages[1].reloadCount)
            assertSame(pages[1], adapter.instantiateItem(container, 1))
            assertTrue(pages[1].isAdded)
            assertEquals(1, pages[1].reloadCount)
            // The refresh is scoped to the page whose content facts changed.
            assertEquals(0, pages[0].reloadCount)
            assertEquals(0, pages[2].reloadCount)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun unknownFactsBecomingKnownDoNotReDecodeThePage() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val provisional = medium(0L).copy(size = 0L, taken = 0L, mediaStoreId = 0L)
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, listOf(provisional),
                fragmentFactory = { ProbeFragment() })
            val page = adapter.instantiateItem(container, 0) as ProbeFragment

            adapter.updateMedia(listOf(provisional.copy(id = 42L, size = 400L, modified = 11L, mediaStoreId = 7L)))

            assertEquals(0, adapter.getItemPosition(page))
            assertEquals(0, page.reloadCount)
            assertSame(page, adapter.instantiateItem(container, 0))
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun typeChangeAtTheSamePathStillReplacesTheOldPage() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val photo = medium(10L)
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, listOf(photo),
                fragmentFactory = { ProbeFragment() })
            val old = adapter.instantiateItem(container, 0) as ProbeFragment

            adapter.updateMedia(listOf(photo.copy(type = 2)))

            assertFalse(adapter.lastPublicationRetainedPages)
            assertEquals(androidx.viewpager.widget.PagerAdapter.POSITION_NONE, adapter.getItemPosition(old))
            assertEquals(0, old.reloadCount)
            assertNotSame(old, adapter.instantiateItem(container, 0))
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun stateSavedInstantiationUsesRealViewPlaceholderAndRecreatesAfterResume() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, listOf(medium(10L)), fragmentFactory = { ProbeFragment() })

            controller.saveInstanceState(Bundle())
            assertTrue(host.supportFragmentManager.isStateSaved)
            val deferred = adapter.instantiateItem(container, 0)
            assertTrue(deferred is View)
            assertSame(container, (deferred as View).parent)

            controller.resume()
            adapter.onHostResumed()
            assertFalse(host.supportFragmentManager.isStateSaved)
            adapter.destroyItem(container, 0, deferred)
            val page = adapter.instantiateItem(container, 0)
            assertTrue(page is ProbeFragment)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun accessWindowUpdateReplacesDeferredPageOnlyAfterPathIsApproved() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get().apply { allowedPaths = emptySet() }
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val medium = medium(10L)
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, listOf(medium),
                fragmentFactory = { ProbeFragment() })
            val placeholder = adapter.instantiateItem(container, 0)
            assertTrue(placeholder is View)

            host.allowedPaths = setOf(medium.path)
            adapter.onAccessWindowUpdated()
            adapter.destroyItem(container, 0, placeholder)
            val page = adapter.instantiateItem(container, 0)
            assertTrue(page is ProbeFragment)
            assertEquals(medium.path,
                (((page as ProbeFragment).arguments?.getSerializable(MEDIUM)) as Medium).path)
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun explicitSamePathInvalidationReDecodesTheLivePageInsteadOfReplacingIt() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val items = listOf(medium(10L), medium(10L, "b.jpg"))
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, items, fragmentFactory = { ProbeFragment() })
            val old = adapter.instantiateItem(container, 0) as ProbeFragment
            val neighbor = adapter.instantiateItem(container, 1) as ProbeFragment
            org.fossify.gallery.helpers.ViewerContentInvalidationRegistry.invalidate(items[0].path)

            // The identical catalog must not swallow the explicit invalidation.
            assertTrue(adapter.updateMedia(items))

            assertEquals(0, adapter.getItemPosition(old))
            assertEquals(1, old.reloadCount)
            assertSame(old, adapter.instantiateItem(container, 0))
            assertTrue(old.isAdded)
            assertEquals(items[0].path, ((old.arguments!!.getSerializable(MEDIUM) as Medium).path))
            // Only the invalidated path is decoded again.
            assertEquals(0, neighbor.reloadCount)
            assertEquals(1, old.reloadCount)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun deletingCurrentPathRebindsReplacementByIdentityRatherThanReusingItsPosition() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val items = (0 until 30).map { medium(10, "$it.jpg") }
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, items, fragmentFactory = { ProbeFragment() })
            val old = adapter.instantiateItem(container, 15) as ProbeFragment
            val fresh = items.filterNot { it.path == items[15].path }
            adapter.updateMedia(fresh)
            assertEquals(androidx.viewpager.widget.PagerAdapter.POSITION_NONE, adapter.getItemPosition(old))
            val target = org.fossify.gallery.helpers.ViewerPositionPolicy.resolve(fresh, items[15].path, 15)
            assertEquals(15, target)
            val replacement = adapter.instantiateItem(container, target) as ProbeFragment
            assertNotSame(old, replacement)
            assertEquals(items[16].path, (replacement.arguments!!.getSerializable(MEDIUM) as Medium).path)
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun deletionSpecificPolicyPublishesPreviousNeighborFragmentWithoutRebuildingAdapter() {
        val controller = Robolectric.buildActivity(Host::class.java).setup()
        try {
            val host = controller.get()
            val container = FrameLayout(host).apply { id = View.generateViewId() }
            host.setContentView(container)
            val oldMedia = (0 until 4).map { medium(10, "${'A' + it}.jpg") }
            val adapter = MyPagerAdapter(host, host.supportFragmentManager, oldMedia,
                fragmentFactory = { ProbeFragment() })
            val deleted = oldMedia[2]
            val oldFragment = adapter.instantiateItem(container, 2) as ProbeFragment
            val fresh = oldMedia.filterNot { it.path == deleted.path }
            val target = ViewerDeletionNavigationPolicy.resolve(
                oldMedia, fresh, deleted.path, deleted.path, null, 2,
                oldMedia.map { it.path }
            )!!

            assertEquals(1, target)
            assertTrue(adapter.updateMedia(fresh))
            assertEquals(androidx.viewpager.widget.PagerAdapter.POSITION_NONE, adapter.getItemPosition(oldFragment))
            val replacement = adapter.instantiateItem(container, target) as ProbeFragment

            assertNotSame(oldFragment, replacement)
            assertEquals(oldMedia[1].path,
                (replacement.arguments!!.getSerializable(MEDIUM) as Medium).path)
            assertEquals(3, adapter.count)
        } finally { controller.pause().stop().destroy() }
    }

}
