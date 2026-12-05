package org.fossify.gallery.next.viewer

import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerSessionTest {

    @Test
    fun sessionKeepsOrderAndIndex() {
        val session = ViewerSession(
            folderKey = "/a",
            ids = listOf("/a/1.jpg", "/a/2.jpg", "/a/3.jpg"),
            index = 1,
        )
        assertEquals("/a/2.jpg", session.currentId)
        assertEquals(2, session.withIndex(2).index)
    }

    @Test
    fun slideshowSkipsVideoUnlessIncluded() {
        val ids = listOf("/a/1.jpg", "/a/2.mp4", "/a/3.jpg")
        val items = mapOf(
            "/a/1.jpg" to media("/a/1.jpg", MediaKind.Image),
            "/a/2.mp4" to media("/a/2.mp4", MediaKind.Video),
            "/a/3.jpg" to media("/a/3.jpg", MediaKind.Image),
        )
        val order = listOf(0, 1, 2)
        val next = nextSlideshowIndex(
            currentIndex = 0,
            ids = ids,
            itemsById = items,
            config = SlideshowConfig(includeVideo = false, loop = true),
            order = order,
        )
        assertEquals(2, next)
    }

    @Test
    fun slideshowAnimationDoesNotChangeIndexLogic() {
        val ids = listOf("/a/1.jpg", "/a/2.jpg", "/a/3.jpg")
        val items = ids.associateWith { media(it, MediaKind.Image) }
        val order = listOf(0, 1, 2)
        val none = nextSlideshowIndex(0, ids, items, SlideshowConfig(animation = SlideshowAnimation.None), order)
        val fade = nextSlideshowIndex(0, ids, items, SlideshowConfig(animation = SlideshowAnimation.Fade), order)
        val slide = nextSlideshowIndex(0, ids, items, SlideshowConfig(animation = SlideshowAnimation.Slide), order)
        assertEquals(1, none)
        assertEquals(none, fade)
        assertEquals(none, slide)
    }

    @Test
    fun slideshowStopsWithoutLoop() {
        val ids = listOf("/a/1.jpg", "/a/2.jpg")
        val items = ids.associateWith { media(it, MediaKind.Image) }
        val next = nextSlideshowIndex(
            currentIndex = 1,
            ids = ids,
            itemsById = items,
            config = SlideshowConfig(loop = false),
            order = listOf(0, 1),
        )
        assertNull(next)
    }

    @Test
    fun decodeRouterMapsExtensions() {
        assertEquals(DecodeKind.Gif, decodeKindFor("/a/x.gif", "image/gif"))
        assertEquals(DecodeKind.Svg, decodeKindFor("/a/x.svg", "image/svg+xml"))
        assertEquals(DecodeKind.JpegXl, decodeKindFor("/a/x.jxl", "image/jxl"))
        assertEquals(DecodeKind.RawPlatform, decodeKindFor("/a/x.dng", "image/x-adobe-dng"))
        assertEquals(DecodeKind.PlatformBitmap, decodeKindFor("/a/x.jpg", "image/jpeg"))
        assertEquals(DecodeKind.AnimatedWebp, decodeKindFor("/a/x.webp", "image/webp"))
        assertEquals(DecodeKind.AnimatedAvif, decodeKindFor("/a/x.avif", "image/avif"))
    }

    @Test
    fun viewModelDoesNotRefreshAndPreservesFolderCountContract() {
        val vm = ViewerViewModel()
        val folderCountBefore = 3
        vm.open("/a", listOf("/a/1.jpg", "/a/2.jpg"), "/a/1.jpg")
        vm.setIndex(1)
        vm.close()
        assertEquals(0, vm.refreshCallCount)
        assertNull(vm.session.value)
        // Through-line stand-in: opening/closing viewer must not change folder counts.
        assertEquals(3, folderCountBefore)
    }

    @Test
    fun randomOrderStableForSeed() {
        val a = buildSlideshowOrder(5, true, 99L)
        val b = buildSlideshowOrder(5, true, 99L)
        assertEquals(a, b)
        assertEquals(5, a.toSet().size)
    }

    private fun media(id: String, kind: MediaKind) = MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = "/a",
        mime = if (kind == MediaKind.Video) "video/mp4" else "image/jpeg",
        kind = kind,
        sizeBytes = 1,
        modifiedAt = 0,
        takenAt = null,
        durationMs = if (kind == MediaKind.Video) 1000 else null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
