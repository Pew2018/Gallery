package org.fossify.gallery.next.backup

import org.fossify.gallery.next.userdata.AppSettingsFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ThumbnailCacheLimitTransferTest {

    @Test
    fun appearanceTransferRoundTripsTheLimit() {
        val bytes = encodeAppearanceTransfer(AppSettingsFile(videoThumbnailCacheLimitMb = 500))
        val decoded = decodeAppearanceTransfer(bytes)
        assertEquals(500, decoded.videoThumbnailCacheLimitMb)
        val applied = appearanceToAppSettings(decoded, AppSettingsFile(videoThumbnailCacheLimitMb = 300))
        assertEquals(500, applied.videoThumbnailCacheLimitMb)
    }

    @Test
    fun oldBackupWithoutTheLimitLeavesTheCurrentValueAlone() {
        val bytes = encodeAppearanceTransfer(AppSettingsFile(videoThumbnailCacheLimitMb = 500))
        val legacy = bytes.toString(Charsets.UTF_8)
            .replace(",\"videoThumbnailCacheLimitMb\":500", "")
        assertFalse(legacy.contains("videoThumbnailCacheLimitMb"))
        val decoded = decodeAppearanceTransfer(legacy.toByteArray())
        assertNull(decoded.videoThumbnailCacheLimitMb)
        val kept = appearanceToAppSettings(decoded, AppSettingsFile(videoThumbnailCacheLimitMb = 777))
        assertEquals(777, kept.videoThumbnailCacheLimitMb)
    }

    @Test
    fun outOfRangeLimitIsRejectedAsCorrupt() {
        val bad = encodeAppearanceTransfer(AppSettingsFile())
            .toString(Charsets.UTF_8)
            .replace("\"videoThumbnailCacheLimitMb\":300", "\"videoThumbnailCacheLimitMb\":10")
        var rejected = false
        try {
            decodeAppearanceTransfer(bad.toByteArray())
        } catch (_: BackupCorruptException) {
            rejected = true
        }
        assertEquals(true, rejected)
    }
}
