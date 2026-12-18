package org.fossify.gallery.next.files

import org.fossify.gallery.next.index.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidImageFileEditorTest {

    @Test
    fun refusedExtensionsAreNotOpenedForInPlaceEdit() {
        val refused = listOf(
            "heic", "heif", "gif", "avif", "jxl", "svg",
            "dng", "nef", "cr2", "arw", "orf", "rw2", "raf", "pef", "srw",
        )
        for (ext in refused) {
            assertEquals(StillEditKind.Refuse, stillEditKind(ext))
            assertTrue(inPlaceEditRefused(ext, MediaKind.Image))
        }
        assertEquals(StillEditKind.JpegExif, stillEditKind("jpg"))
        assertEquals(StillEditKind.JpegExif, stillEditKind("JPEG"))
        assertEquals(StillEditKind.Reencode, stillEditKind("png"))
        assertEquals(StillEditKind.Reencode, stillEditKind("webp"))
        assertTrue(inPlaceEditRefused("photo.png", MediaKind.Gif))
        assertTrue(inPlaceEditRefused("photo.jpg", MediaKind.Raw))
        assertTrue(inPlaceEditRefused("photo.jpg", MediaKind.Svg))
        assertFalse(inPlaceEditRefused("photo.jpg", MediaKind.Video))
        assertFalse(inPlaceEditRefused("photo.jpg", MediaKind.Image))
    }

    @Test
    fun jpegOrientationComposesClockwiseTurns() {
        assertEquals(6, composeExifOrientation(1, 90))
        assertEquals(3, composeExifOrientation(1, 180))
        assertEquals(8, composeExifOrientation(1, 270))
        assertEquals(3, composeExifOrientation(6, 90))
        assertEquals(1, composeExifOrientation(6, 270))
        assertEquals(8, composeExifOrientation(3, 90))
        assertEquals(1, composeExifOrientation(8, 90))
        assertEquals(7, composeExifOrientation(2, 90))
        assertEquals(2, composeExifOrientation(5, 90))
        assertEquals(6, composeExifOrientation(1, 450))
        assertEquals(1, composeExifOrientation(0, 0))
    }

    @Test
    fun compressFailureDoesNotReplaceTheOriginal() {
        assertFalse(shouldReplaceAfterCompress(compressed = false, tempLength = 20L))
        assertFalse(shouldReplaceAfterCompress(compressed = true, tempLength = 0L))
        assertTrue(shouldReplaceAfterCompress(compressed = true, tempLength = 20L))
    }
}
