package org.fossify.gallery.next.ui

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The date picker speaks UTC days while the file's date is a local instant; these two helpers
 * are the whole conversion, so they are worth pinning down on both sides of UTC.
 */
class FixTakenAtDialogTest {

    private fun zone(id: String): TimeZone = TimeZone.getTimeZone(id)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int, zone: TimeZone): Calendar =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }

    private fun utcFields(dayUtcMillis: Long): Triple<Int, Int, Int> {
        val utc = Calendar.getInstance(zone("UTC")).apply { timeInMillis = dayUtcMillis }
        return Triple(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH) + 1,
            utc.get(Calendar.DAY_OF_MONTH),
        )
    }

    @Test
    fun dayInUtcKeepsTheLocalDayEastOfUtc() {
        val shanghai = zone("Asia/Shanghai")
        val local = at(2021, 10, 15, 19, 21, shanghai)
        val (year, month, day) = utcFields(dayInUtc(local, shanghai))
        assertEquals(Triple(2021, 10, 15), Triple(year, month, day))
    }

    @Test
    fun dayInUtcDoesNotShiftAnEarlyMorningWest() {
        val newYork = zone("America/New_York")
        // 20:21 local is already the next day in UTC; the picker must stay on the 15th.
        val local = at(2021, 10, 15, 20, 21, newYork)
        val (year, month, day) = utcFields(dayInUtc(local, newYork))
        assertEquals(Triple(2021, 10, 15), Triple(year, month, day))
    }

    @Test
    fun combineRoundTripsThroughThePicker() {
        for (id in listOf("UTC", "Asia/Shanghai", "America/New_York", "Pacific/Kiritimati")) {
            val zone = zone(id)
            val local = at(2023, 3, 1, 7, 5, zone)
            val picked = combine(dayInUtc(local, zone), 7, 5, zone)
            assertEquals(id, local.timeInMillis, picked)
        }
    }

    @Test
    fun combineReadsTheDayInLocalTimeNotUtc() {
        val shanghai = zone("Asia/Shanghai")
        val picked = combine(dayInUtc(at(2021, 10, 15, 0, 0, shanghai), shanghai), 9, 30, shanghai)
        val local = Calendar.getInstance(shanghai).apply { timeInMillis = picked }
        assertEquals(2021, local.get(Calendar.YEAR))
        assertEquals(Calendar.OCTOBER, local.get(Calendar.MONTH))
        assertEquals(15, local.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, local.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, local.get(Calendar.MINUTE))
        // Seconds are dropped, so a stamped date never carries a stray fraction.
        assertTrue(local.get(Calendar.SECOND) == 0)
    }

    @Test
    fun typedDateRejectsDaysThatDoNotExist() {
        assertTrue(typedDateUtc(2024, 2, 29) != null)
        assertTrue(typedDateUtc(2023, 2, 29) == null)
        assertTrue(typedDateUtc(2024, 4, 31) == null)
        assertTrue(typedDateUtc(2024, 13, 1) == null)
        assertTrue(typedDateUtc(2024, 0, 1) == null)
        assertTrue(typedDateUtc(2024, 1, 0) == null)
        assertTrue(typedDateUtc(null, 1, 1) == null)
        assertTrue(typedDateUtc(2024, null, 1) == null)
    }

    @Test
    fun typedDateStaysInsideTheRangeThePickerCanShow() {
        assertTrue(typedDateUtc(1899, 12, 31) == null)
        assertTrue(typedDateUtc(2101, 1, 1) == null)
        assertTrue(typedDateUtc(1900, 1, 1) != null)
        assertTrue(typedDateUtc(2100, 12, 31) != null)
    }

    @Test
    fun typedDateIsAUtcMidnightThatCombineThenReadsLocally() {
        val day = requireNotNull(typedDateUtc(2021, 10, 15))
        val utc = Calendar.getInstance(zone("UTC")).apply { timeInMillis = day }
        assertEquals(0, utc.get(Calendar.HOUR_OF_DAY))
        // The same day fed through the dialog's own conversion comes back as that local day.
        val shanghai = zone("Asia/Shanghai")
        val picked = combine(day, 7, 5, shanghai)
        val local = Calendar.getInstance(shanghai).apply { timeInMillis = picked }
        assertEquals(2021, local.get(Calendar.YEAR))
        assertEquals(Calendar.OCTOBER, local.get(Calendar.MONTH))
        assertEquals(15, local.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, local.get(Calendar.HOUR_OF_DAY))
    }
}
