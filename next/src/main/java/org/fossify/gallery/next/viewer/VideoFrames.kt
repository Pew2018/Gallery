package org.fossify.gallery.next.viewer

import java.io.File

/** Where extracted video frames are written. */
enum class FrameExportLocation {
    /** The folder that contains the video being previewed. */
    CurrentFolder,

    /** A folder the user picked once and can change in settings. */
    ChosenFolder,
}

/**
 * Result of resolving the export directory before any bitmap is decoded.
 * [Ready] is a directory the process can write. [NeedsSetup] means the user has
 * not confirmed a location yet, or chose a folder without picking one.
 */
sealed class FrameExportDirectory {
    data class Ready(val directory: File) : FrameExportDirectory()
    data object NeedsSetup : FrameExportDirectory()
    data object Unwritable : FrameExportDirectory()
}

/** What the viewer should tell the user after a frame-mode or export attempt. */
sealed class FrameNotice {
    data class Exported(val path: String) : FrameNotice()
    data object NeedsSetup : FrameNotice()
    data object Unwritable : FrameNotice()
    data object Failed : FrameNotice()
    data object WrongSize : FrameNotice()
    data object IndexFailed : FrameNotice()
}

/**
 * Holds the clock position of the frame the paused player is showing, so the
 * 250ms position poll does not walk the label off that frame.
 */
class PinnedFrameClock {
    var pinnedMs: Long? = null
}

/**
 * Previous / next / export are usable only while frame mode is on, playback is
 * paused, and the frame index has been read. Ending on the last frame still
 * counts as paused: the next-frame button is disabled separately.
 */
fun frameActionsEnabled(frameMode: Boolean, playing: Boolean, indexReady: Boolean): Boolean =
    frameMode && !playing && indexReady

fun canStepToPreviousFrame(index: Int): Boolean = index > 0

fun canStepToNextFrame(index: Int, count: Int): Boolean =
    count > 0 && index >= 0 && index < count - 1

/**
 * Largest index whose timestamp is at or before [positionUs].
 * A position before the first frame stays on frame 0. An empty index returns -1.
 */
fun frameIndexAtOrBefore(timestampsUs: LongArray, positionUs: Long): Int {
    if (timestampsUs.isEmpty()) return -1
    var lo = 0
    var hi = timestampsUs.lastIndex
    var found = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (timestampsUs[mid] <= positionUs) {
            found = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return if (found < 0) 0 else found
}

/** Closest frame to [positionUs]. Ties keep the earlier frame. */
fun nearestFrameIndex(timestampsUs: LongArray, positionUs: Long): Int {
    if (timestampsUs.isEmpty()) return -1
    val atOrBefore = frameIndexAtOrBefore(timestampsUs, positionUs)
    val next = (atOrBefore + 1).coerceAtMost(timestampsUs.lastIndex)
    if (next == atOrBefore) return atOrBefore
    val beforeDelta = positionUs - timestampsUs[atOrBefore]
    val afterDelta = timestampsUs[next] - positionUs
    return if (afterDelta < beforeDelta) next else atOrBefore
}

fun steppedFrameIndex(index: Int, delta: Int, count: Int): Int {
    if (count <= 0) return -1
    val start = index.coerceIn(0, count - 1)
    return (start + delta).coerceIn(0, count - 1)
}

/**
 * Player seeks are in whole milliseconds. Ceil the sample time so the seek
 * lands on this frame rather than the one before it.
 */
fun frameSeekPositionMs(timestampUs: Long): Long {
    if (timestampUs <= 0L) return 0L
    return (timestampUs + 999L) / 1000L
}

/** `hh-mm-ss-mmm`, stable for a given millisecond and safe in a file name. */
fun frameTimecode(positionMs: Long): String {
    val clamped = positionMs.coerceAtLeast(0L)
    val millis = clamped % 1000L
    val totalSeconds = clamped / 1000L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L
    return "%02d-%02d-%02d-%03d".format(hours, minutes, seconds, millis)
}

fun frameExportBaseName(displayName: String, positionMs: Long): String {
    val stem = displayName.substringBeforeLast('.', displayName).ifBlank { displayName }
    val safe = stem.replace(ILLEGAL_FILE_CHARS, "_").trim().trim('.').ifBlank { "frame" }
    return safe + "_" + frameTimecode(positionMs)
}

/**
 * First free `name.jpg`, then `name_2.jpg`, and so on. Never returns a path
 * that already exists.
 */
fun allocateExportFile(directory: File, baseName: String): File {
    val first = File(directory, "$baseName.jpg")
    if (!first.exists()) return first
    var suffix = 2
    while (true) {
        val candidate = File(directory, "${baseName}_$suffix.jpg")
        if (!candidate.exists()) return candidate
        suffix++
    }
}

fun frameExportDirectory(
    configured: Boolean,
    location: FrameExportLocation,
    chosenFolder: String,
    videoPath: String,
): FrameExportDirectory {
    if (!configured) return FrameExportDirectory.NeedsSetup
    val directory = when (location) {
        FrameExportLocation.CurrentFolder -> File(videoPath).parentFile
        FrameExportLocation.ChosenFolder ->
            chosenFolder.trim().takeIf { it.isNotEmpty() }?.let { File(it) }
    } ?: return FrameExportDirectory.NeedsSetup
    if (!directory.isDirectory || !directory.canWrite()) return FrameExportDirectory.Unwritable
    return FrameExportDirectory.Ready(directory)
}

/**
 * A decoded frame matches the preview when it is the display size, or larger
 * by at most a codec-alignment pad. A smaller bitmap is a downscale and is rejected.
 * Unknown display size (zeros) accepts the bitmap. Swapped axes are accepted
 * because some decoders report the stored orientation and some the display one.
 */
fun frameMatchesDisplay(
    bitmapWidth: Int,
    bitmapHeight: Int,
    displayWidth: Int,
    displayHeight: Int,
): Boolean {
    if (displayWidth <= 0 || displayHeight <= 0) return true
    return matchesAxis(bitmapWidth, bitmapHeight, displayWidth, displayHeight) ||
        matchesAxis(bitmapWidth, bitmapHeight, displayHeight, displayWidth)
}

private fun matchesAxis(bitmapWidth: Int, bitmapHeight: Int, displayWidth: Int, displayHeight: Int): Boolean {
    if (bitmapWidth < displayWidth || bitmapHeight < displayHeight) return false
    return bitmapWidth - displayWidth <= ALIGNMENT_PAD_PX &&
        bitmapHeight - displayHeight <= ALIGNMENT_PAD_PX
}

/** Sort, drop duplicates, and drop negative times. Presentation order, not decode order. */
fun normalizeFrameTimestamps(rawUs: LongArray): LongArray {
    if (rawUs.isEmpty()) return longArrayOf()
    val unique = sortedSetOf<Long>()
    for (time in rawUs) {
        if (time >= 0L) unique.add(time)
    }
    return unique.toLongArray()
}

private val ILLEGAL_FILE_CHARS = Regex("""[\\/:*?"<>|]""")

private const val ALIGNMENT_PAD_PX = 16
