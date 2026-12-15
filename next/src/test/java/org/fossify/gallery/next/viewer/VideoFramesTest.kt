package org.fossify.gallery.next.viewer

import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFramesTest {
    private val frames = longArrayOf(0L, 33_333L, 66_666L, 100_000L)

    @Test
    fun actionsNeedPauseAndAnIndex() {
        assertFalse(frameActionsEnabled(frameMode = true, playing = true, indexReady = true))
        assertFalse(frameActionsEnabled(frameMode = true, playing = false, indexReady = false))
        assertFalse(frameActionsEnabled(frameMode = false, playing = false, indexReady = true))
        assertTrue(frameActionsEnabled(frameMode = true, playing = false, indexReady = true))
    }

    @Test
    fun stepStopsAtTheEnds() {
        assertFalse(canStepToPreviousFrame(0))
        assertTrue(canStepToPreviousFrame(1))
        assertFalse(canStepToNextFrame(3, 4))
        assertTrue(canStepToNextFrame(2, 4))
        assertEquals(0, steppedFrameIndex(0, -1, 4))
        assertEquals(3, steppedFrameIndex(3, 1, 4))
        assertEquals(2, steppedFrameIndex(1, 1, 4))
    }

    @Test
    fun atOrBeforeKeepsTheDisplayedFrame() {
        assertEquals(0, frameIndexAtOrBefore(frames, 0L))
        assertEquals(0, frameIndexAtOrBefore(frames, 10_000L))
        assertEquals(1, frameIndexAtOrBefore(frames, 33_333L))
        assertEquals(1, frameIndexAtOrBefore(frames, 50_000L))
        assertEquals(3, frameIndexAtOrBefore(frames, 500_000L))
        assertEquals(0, frameIndexAtOrBefore(frames, -1L))
        assertEquals(-1, frameIndexAtOrBefore(longArrayOf(), 0L))
    }

    @Test
    fun nearestFrameBreaksTiesTowardTheEarlierFrame() {
        val pair = longArrayOf(0L, 100L)
        assertEquals(0, nearestFrameIndex(pair, 50L))
        assertEquals(0, nearestFrameIndex(pair, 49L))
        assertEquals(1, nearestFrameIndex(pair, 51L))
        assertEquals(2, nearestFrameIndex(frames, 66_666L))
        assertEquals(0, nearestFrameIndex(longArrayOf(5_000L), 0L))
    }

    @Test
    fun seekCeilKeepsTheSampleInsideTheTargetMillisecond() {
        assertEquals(0L, frameSeekPositionMs(0L))
        assertEquals(1L, frameSeekPositionMs(1L))
        assertEquals(34L, frameSeekPositionMs(33_333L))
        assertEquals(34L, frameSeekPositionMs(33_001L))
    }

    @Test
    fun timecodeAndFileNameAvoidCollisionsAndIllegalCharacters() {
        assertEquals("00-01-23-040", frameTimecode(83_040L))
        assertEquals("01-02-03-040", frameTimecode(3_723_040L))
        assertEquals("clip_00-01-23-040", frameExportBaseName("clip.mp4", 83_040L))
        assertEquals("a_b_c_00-00-00-000", frameExportBaseName("a/b:c.mp4", 0L))
        assertEquals("frame_00-00-00-000", frameExportBaseName("...", 0L))
    }

    @Test
    fun allocateSkipsExistingFiles() {
        val dir = createTempDirectory("frames").toFile()
        val first = allocateExportFile(dir, "clip_00-00-01-000")
        assertEquals("clip_00-00-01-000.jpg", first.name)
        assertTrue(first.createNewFile())
        val second = allocateExportFile(dir, "clip_00-00-01-000")
        assertEquals("clip_00-00-01-000_2.jpg", second.name)
        assertFalse(second.exists())
    }

    @Test
    fun directoryFollowsTheConfirmedChoice() {
        val root = createTempDirectory("export-root").toFile()
        val video = File(root, "clip.mp4")
        assertTrue(
            frameExportDirectory(false, FrameExportLocation.CurrentFolder, "", video.path)
                is FrameExportDirectory.NeedsSetup,
        )
        val current = frameExportDirectory(true, FrameExportLocation.CurrentFolder, "", video.path)
        assertEquals(root.absolutePath, (current as FrameExportDirectory.Ready).directory.absolutePath)
        assertTrue(
            frameExportDirectory(true, FrameExportLocation.ChosenFolder, "  ", video.path)
                is FrameExportDirectory.NeedsSetup,
        )
        assertTrue(
            frameExportDirectory(true, FrameExportLocation.ChosenFolder, File(root, "missing").path, video.path)
                is FrameExportDirectory.Unwritable,
        )
        val chosen = frameExportDirectory(true, FrameExportLocation.ChosenFolder, root.path, video.path)
        assertEquals(root.absolutePath, (chosen as FrameExportDirectory.Ready).directory.absolutePath)
    }

    @Test
    fun displayMatchRejectsADownscaleAndAllowsAlignmentPadding() {
        assertTrue(frameMatchesDisplay(1920, 1080, 1920, 1080))
        assertTrue(frameMatchesDisplay(1920, 1088, 1920, 1080))
        assertTrue(frameMatchesDisplay(1080, 1920, 1920, 1080))
        assertFalse(frameMatchesDisplay(1280, 720, 1920, 1080))
        assertTrue(frameMatchesDisplay(640, 360, 0, 0))
    }

    @Test
    fun normalizeSortsAndDropsDuplicates() {
        val normalized = normalizeFrameTimestamps(longArrayOf(66_666L, 0L, 33_333L, 33_333L, -1L))
        assertEquals(3, normalized.size)
        assertEquals(0L, normalized[0])
        assertEquals(33_333L, normalized[1])
        assertEquals(66_666L, normalized[2])
    }
}
