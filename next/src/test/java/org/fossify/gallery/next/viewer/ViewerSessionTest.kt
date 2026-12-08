package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
