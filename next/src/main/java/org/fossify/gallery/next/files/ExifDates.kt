package org.fossify.gallery.next.files

import java.util.Locale
import java.util.TimeZone

/**
 * EXIF time helpers shared by the capture-date writer (D084).
 *
 * EXIF stores a wall clock plus an optional UTC offset, and the offset is what keeps the stamp
 * unambiguous once the file leaves the zone it was written in. The format is `+hh:mm` / `-hh:mm`,
 * which is also what every other reader expects.
 */

/** [offsetMinutes] east of UTC as EXIF's `+hh:mm` / `-hh:mm`. */
internal fun exifOffsetLabel(offsetMinutes: Int): String {
    val abs = if (offsetMinutes < 0) -offsetMinutes else offsetMinutes
    return String.format(
        Locale.US,
        "%s%02d:%02d",
        if (offsetMinutes < 0) "-" else "+",
        abs / 60,
        abs % 60,
    )
}

/**
 * [epochMs]'s offset in [zone] as an EXIF label.
 *
 * Read per instant rather than per zone, so a photo taken under DST keeps the offset it was
 * taken with instead of the one the zone happens to have today.
 */
internal fun exifOffsetLabel(zone: TimeZone, epochMs: Long): String =
    exifOffsetLabel(zone.getOffset(epochMs) / 60_000)
