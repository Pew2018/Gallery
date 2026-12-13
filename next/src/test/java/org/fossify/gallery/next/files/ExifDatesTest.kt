package org.fossify.gallery.next.files

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * EXIF keeps a wall clock and an offset; a wrong offset silently moves the photo by the
 * difference when another app reads it (D084). These pin the format and the DST case.
 */
class ExifDatesTest {

    private fun utc(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis

    @Test
    fun formatsWholeAndHalfHourOffsets() {
        assertEquals("+00:00", exifOffsetLabel(0))
        assertEquals("+08:00", exifOffsetLabel(480))
        assertEquals("-05:00", exifOffsetLabel(-300))
        assertEquals("-03:30", exifOffsetLabel(-210))
        assertEquals("+05:45", exifOffsetLabel(345))
    }

    @Test
    fun readsTheOffsetOfTheInstantNotOfTheZone() {
        val newYork = TimeZone.getTimeZone("America/New_York")
        // January is EST (-05:00), July is EDT (-04:00): the same zone, two offsets.
        assertEquals("-05:00", exifOffsetLabel(newYork, utc(2024, 1, 15)))
        assertEquals("-04:00", exifOffsetLabel(newYork, utc(2024, 7, 15)))
    }

    @Test
    fun keepsALabelPerInstantAcrossTheDstChange() {
        val berlin = TimeZone.getTimeZone("Europe/Berlin")
        assertEquals("+01:00", exifOffsetLabel(berlin, utc(2024, 3, 30)))
        assertEquals("+02:00", exifOffsetLabel(berlin, utc(2024, 4, 1)))
    }
}
