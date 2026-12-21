package org.fossify.gallery.next.backup

import kotlinx.coroutines.runBlocking
import org.fossify.gallery.next.userdata.AppSettingsFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    @Test
    fun settingsZipExportAndRestoreCarriesTheLimit() {
        val zip = buildTransferZip(
            TransferSnapshot(appearance = AppSettingsFile(videoThumbnailCacheLimitMb = 1024)),
            SETTINGS_TRANSFER_KINDS,
        )
        val parsed = parseTransferBytes(zip, "gallery-settings.zip")
        assertTrue(parsed.preview.includesAppearance)
        val scoped = parsed.scopedTo(SETTINGS_TRANSFER_KINDS)
            ?: throw AssertionError("settings scope dropped appearance")
        var restored: Int? = null
        val result = runBlocking {
            applyTransferEntries(scoped.selecting(setOf(TransferKind.Appearance))) { kind, bytes ->
                if (kind == TransferKind.Appearance) {
                    val next = appearanceToAppSettings(
                        decodeAppearanceTransfer(bytes),
                        AppSettingsFile(videoThumbnailCacheLimitMb = 300),
                    )
                    restored = next.videoThumbnailCacheLimitMb
                }
            }
        }
        assertTrue(result is TransferApplyResult.Success)
        assertTrue(TransferKind.Appearance in (result as TransferApplyResult.Success).applied)
        assertEquals(1024, restored)
    }

    @Test
    fun exportAllContainsTheLimitInTheAppearanceEntry() {
        val zip = buildTransferZip(
            TransferSnapshot(appearance = AppSettingsFile(videoThumbnailCacheLimitMb = 2048)),
            TransferKind.entries.toSet(),
        )
        val parsed = parseTransferZip(zip)
        val entry = parsed.entries[TransferKind.Appearance.entryName]
            ?: throw AssertionError("appearance entry missing")
        assertEquals(2048, decodeAppearanceTransfer(entry).videoThumbnailCacheLimitMb)
    }

    @Test
    fun singleAppearanceFileIsSniffedAndRestored() {
        val bytes = encodeAppearanceTransfer(AppSettingsFile(videoThumbnailCacheLimitMb = 777))
        val parsed = parseTransferBytes(bytes)
        assertEquals(setOf(TransferKind.Appearance), parsed.preview.kinds)
        val next = appearanceToAppSettings(
            decodeAppearanceTransfer(bytes),
            AppSettingsFile(videoThumbnailCacheLimitMb = 50),
        )
        assertEquals(777, next.videoThumbnailCacheLimitMb)
    }

}
