package org.fossify.gallery.next.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExifPreserveTest {

    @Test
    fun roundTripKeepsDescriptiveExifAndNormalizesOrientation() {
        val captured = captureExif { tag ->
            when (tag) {
                TAG_MAKE -> "Fossify"
                TAG_MODEL -> "Camera"
                TAG_DATETIME_ORIGINAL -> "2020:01:02 03:04:05"
                TAG_DATETIME -> "2020:01:02 03:04:05"
                TAG_GPS_LATITUDE -> "30/1,0/1,0/1"
                TAG_GPS_LONGITUDE -> "120/1,0/1,0/1"
                TAG_ORIENTATION -> "6"
                TAG_IMAGE_WIDTH -> "4000"
                TAG_PIXEL_X_DIMENSION -> "4000"
                "NotARealTag" -> "nope"
                else -> null
            }
        }
        assertEquals("Fossify", captured[TAG_MAKE])
        assertEquals("6", captured[TAG_ORIENTATION])
        assertNull(captured[TAG_IMAGE_WIDTH])
        assertNull(captured["NotARealTag"])
        assertFalse(PRESERVED_EXIF_TAGS.contains(TAG_ORIENTATION))
        assertFalse(PRESERVED_EXIF_TAGS.contains(TAG_IMAGE_WIDTH))

        val destination = mapOf(
            TAG_IMAGE_WIDTH to "800",
            TAG_IMAGE_LENGTH to "600",
            TAG_ORIENTATION to "3",
            TAG_MAKE to "Encoder",
        )
        val merged = mergeExifForSave(captured, destination)
        assertEquals("Fossify", merged[TAG_MAKE])
        assertEquals("Camera", merged[TAG_MODEL])
        assertEquals("2020:01:02 03:04:05", merged[TAG_DATETIME_ORIGINAL])
        assertEquals("30/1,0/1,0/1", merged[TAG_GPS_LATITUDE])
        assertEquals("120/1,0/1,0/1", merged[TAG_GPS_LONGITUDE])
        assertEquals("800", merged[TAG_IMAGE_WIDTH])
        assertEquals("600", merged[TAG_IMAGE_LENGTH])
        assertEquals(ORIENTATION_NORMAL, merged[TAG_ORIENTATION])
        assertNull(merged[TAG_PIXEL_X_DIMENSION])

        val again = mergeExifForSave(merged, merged)
        assertEquals(ORIENTATION_NORMAL, again[TAG_ORIENTATION])
        assertEquals("Fossify", again[TAG_MAKE])
        assertEquals("800", again[TAG_IMAGE_WIDTH])
    }

    @Test
    fun emptyCaptureStillWritesNormalOrientation() {
        val written = exifToWriteBack(emptyMap())
        assertEquals(ORIENTATION_NORMAL, written[TAG_ORIENTATION])
        assertEquals(1, written.size)
        val merged = mergeExifForSave(emptyMap(), mapOf(TAG_IMAGE_WIDTH to "10"))
        assertEquals("10", merged[TAG_IMAGE_WIDTH])
        assertEquals(ORIENTATION_NORMAL, merged[TAG_ORIENTATION])
    }

    @Test
    fun orientationBakeMatchesExifValues() {
        assertEquals(0, orientationDegrees("1"))
        assertEquals(0, orientationDegrees(null))
        assertEquals(90, orientationDegrees("6"))
        assertEquals(270, orientationDegrees("8"))
        assertEquals(180, orientationDegrees("3"))
        assertTrue(orientationMirrored("2"))
        assertTrue(orientationMirrored("4"))
        assertTrue(orientationMirrored("5"))
        assertTrue(orientationMirrored("7"))
        assertFalse(orientationMirrored("6"))
        assertFalse(orientationMirrored("1"))
    }
}
