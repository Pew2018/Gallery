package org.fossify.gallery.next.userdata

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ThumbnailCacheLimitSettingsTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun limitDefaultsTo300MbAndIsClampedTo50MbThrough3Gb() {
        assertEquals(300, AppSettingsFile().videoThumbnailCacheLimitMb)
        assertEquals(50, AppSettingsFile(videoThumbnailCacheLimitMb = 1).normalized().videoThumbnailCacheLimitMb)
        assertEquals(
            3072,
            AppSettingsFile(videoThumbnailCacheLimitMb = 99_999).normalized().videoThumbnailCacheLimitMb,
        )
        assertEquals(
            500,
            AppSettingsFile(videoThumbnailCacheLimitMb = 500).normalized().videoThumbnailCacheLimitMb,
        )
    }

    @Test
    fun storePersistsAndClampsTheSelectedLimit() {
        val dir = temp.newFolder("app-settings")
        val store = FileAppSettingsStore(dir)
        assertEquals(300, store.state.value.videoThumbnailCacheLimitMb)

        store.setVideoThumbnailCacheLimitMb(1024)
        assertEquals(1024, store.state.value.videoThumbnailCacheLimitMb)
        // A fresh store reads the written file back.
        assertEquals(1024, FileAppSettingsStore(dir).state.value.videoThumbnailCacheLimitMb)

        store.setVideoThumbnailCacheLimitMb(5)
        assertEquals(50, store.state.value.videoThumbnailCacheLimitMb)
        store.setVideoThumbnailCacheLimitMb(10_000)
        assertEquals(3072, store.state.value.videoThumbnailCacheLimitMb)
    }

    @Test
    fun oldSettingsFileWithoutTheKeyFallsBackTo300Mb() {
        val dir = temp.newFolder("legacy-settings")
        java.io.File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1,"options":{}}""")
        // The file is not the expected schema shape, so it also falls back cleanly.
        assertEquals(300, FileAppSettingsStore(dir).state.value.videoThumbnailCacheLimitMb)

        java.io.File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1}""")
        assertEquals(300, FileAppSettingsStore(dir).state.value.videoThumbnailCacheLimitMb)
    }
}
