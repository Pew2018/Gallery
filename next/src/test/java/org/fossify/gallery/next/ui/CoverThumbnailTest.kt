package org.fossify.gallery.next.ui

import org.fossify.gallery.next.ui.isOpaqueViewerImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverThumbnailTest {

    @Test
    fun sampleSizeFollowsTheLongestEdge() {
        // A tall screenshot must downsample even though its short side is already
        // below the target. The old AND-based check returned 1 here and decoded
        // the full 1080x8000 bitmap into memory.
        assertEquals(2, sampleSize(1080, 8000, 2048))
        assertEquals(2, sampleSize(800, 8000, 2048))
        // A wide image is symmetric.
        assertEquals(2, sampleSize(8000, 1080, 2048))
    }

    @Test
    fun aFlightNeverPaintsAPlaceholder() {
        // In flight the layer sits on top of the cell that is still on screen, so a matte
        // here is the white flash over the thumbnail area (D068).
        assertEquals(false, shouldPaintPlaceholder(hasBitmap = false, drawPlaceholder = false, inFlight = true))
        assertEquals(false, shouldPaintPlaceholder(hasBitmap = false, drawPlaceholder = true, inFlight = true))
        assertEquals(false, shouldPaintPlaceholder(hasBitmap = true, drawPlaceholder = true, inFlight = true))
    }

    @Test
    fun aSettledThumbnailKeepsItsPlaceholderRules() {
        // Until the bitmap arrives the cell shows its hashed block, not a hole.
        assertEquals(true, shouldPaintPlaceholder(hasBitmap = false, drawPlaceholder = false, inFlight = false))
        assertEquals(true, shouldPaintPlaceholder(hasBitmap = true, drawPlaceholder = true, inFlight = false))
        assertEquals(false, shouldPaintPlaceholder(hasBitmap = true, drawPlaceholder = false, inFlight = false))
    }

    @Test
    fun imagePlaceholderIsStableForAPath() {
        val path = "/storage/emulated/0/DCIM/exit.jpg"
        val color = imagePlaceholderColor(path)
        assertEquals(color, imagePlaceholderColor(path))
        assertEquals(1f, color.alpha, 0.001f)
        // A different path is allowed to share a tone — there are only eight —
        // but the function must not collapse every path onto one colour.
        val seen = (0 until 32).map { imagePlaceholderColor("/storage/p$it.jpg") }.toSet()
        assertTrue(seen.size > 1)
    }

    @Test
    fun sampleSizeStaysAtOneForSmallOrEmptyInputs() {
        assertEquals(1, sampleSize(100, 100, 2048))
        assertEquals(1, sampleSize(4032, 3024, 2048))
        assertEquals(1, sampleSize(0, 8000, 2048))
        assertEquals(1, sampleSize(8000, 0, 2048))
        assertEquals(1, sampleSize(-1, 8000, 2048))
    }

    @Test
    fun coversBehindTheViewerOnlyDecodeForTheLandingCell() {
        val policy = CoverDecodePolicy(defer = true, allowId = "/storage/DCIM/a.jpg")
        // A grid cell that just scrolled into view behind the opaque viewer keeps its
        // placeholder; decoding it would compete with the pager's own decodes.
        assertEquals(true, shouldDeferCoverDecode(policy, "/storage/DCIM/b.jpg"))
        // The cell the close flight lands on still decodes so its cover is ready.
        assertEquals(false, shouldDeferCoverDecode(policy, "/storage/DCIM/a.jpg"))
        // Outside a viewer nothing is deferred.
        assertEquals(false, shouldDeferCoverDecode(CoverDecodePolicy(defer = false), "/storage/DCIM/b.jpg"))
        // Album covers have no file id to match and are deferred with everything else.
        assertEquals(true, shouldDeferCoverDecode(policy, null))
    }

    @Test
    fun videoCoversAlwaysUseTheFirstFrameInsteadOfStoreThumbnails() {
        // MediaStore video thumbnails may come from a different representative frame;
        // video covers decode the first frame at t=0 to match the player before playback.
        assertEquals(false, coverUsesStoreThumbnail(video = true, sdkInt = 34, mediaStoreId = 12L))
        assertEquals(false, coverUsesStoreThumbnail(video = true, sdkInt = 26, mediaStoreId = null))
        assertEquals(0L, VIDEO_FIRST_FRAME_US)
        // Images still take the oriented system thumbnail when it is available.
        assertEquals(true, coverUsesStoreThumbnail(video = false, sdkInt = 29, mediaStoreId = 12L))
        assertEquals(false, coverUsesStoreThumbnail(video = false, sdkInt = 28, mediaStoreId = 12L))
        assertEquals(false, coverUsesStoreThumbnail(video = false, sdkInt = 34, mediaStoreId = null))
    }

    @Test
    fun onlyOpaquePhotoFormatsDropTheCoverUnderTheDecode() {
        // Opaque camera formats: the cover crop underneath is fully hidden once the
        // decode has faded in.
        assertTrue(isOpaqueViewerImage("/storage/DCIM/IMG_0001.JPG", "image/jpeg"))
        assertTrue(isOpaqueViewerImage("/storage/DCIM/IMG_0002.heic", "image/heic"))
        assertTrue(isOpaqueViewerImage("/storage/DCIM/raw.dng", "image/x-adobe-dng"))
        // Alpha-capable formats keep it so transparent pixels still show the cover.
        assertEquals(false, isOpaqueViewerImage("/storage/Pictures/a.png", "image/png"))
        assertEquals(false, isOpaqueViewerImage("/storage/Pictures/a.webp", "image/webp"))
        assertEquals(false, isOpaqueViewerImage("/storage/Pictures/a.gif", "image/gif"))
        assertEquals(false, isOpaqueViewerImage("/storage/Pictures/a.svg", "image/svg+xml"))
        assertEquals(false, isOpaqueViewerImage("/storage/Pictures/a.avif", "image/avif"))
        assertEquals(false, isOpaqueViewerImage("/storage/Pictures/a.jxl", "image/jxl"))
    }
}
