package org.fossify.gallery.next.security

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LockStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun roundTripKeepsEachLockSeparate() {
        val dir = temp.newFolder("userdata")
        val store = FileLockStore(dir)
        assertTrue(store.set(LockKind.App, LockConfig()))
        assertTrue(store.set(LockKind.Hidden, LockConfig(method = LockMethod.Pin, pin = "1234")))
        assertTrue(
            store.set(
                LockKind.ExcludedVisible,
                LockConfig(method = LockMethod.Pattern, pattern = listOf(0, 1, 2, 5)),
            ),
        )
        assertTrue(
            store.set(
                LockKind.Delete,
                LockConfig(
                    method = LockMethod.Biometric,
                    pin = "9876",
                    biometricBackup = BackupMethod.Pin,
                ),
            ),
        )
        assertTrue(
            store.set(
                LockKind.Favorites,
                LockConfig(
                    method = LockMethod.Biometric,
                    pattern = listOf(0, 3, 6, 7, 8),
                    biometricBackup = BackupMethod.Pattern,
                ),
            ),
        )
        assertTrue(
            store.set(
                LockKind.PhotoConfigs,
                LockConfig(method = LockMethod.Pattern, pattern = listOf(2, 4, 6, 8)),
            ),
        )

        val reloaded = FileLockStore(dir)
        assertEquals(LockMethod.Off, reloaded.config(LockKind.App).method)
        assertNull(reloaded.config(LockKind.App).pin)
        assertEquals("1234", reloaded.config(LockKind.Hidden).pin)
        assertEquals(listOf(0, 1, 2, 5), reloaded.config(LockKind.ExcludedVisible).pattern)
        assertEquals(LockMethod.Biometric, reloaded.config(LockKind.Delete).method)
        assertEquals(BackupMethod.Pin, reloaded.config(LockKind.Delete).biometricBackup)
        assertEquals("9876", reloaded.config(LockKind.Delete).pin)
        assertEquals(BackupMethod.Pattern, reloaded.config(LockKind.Favorites).biometricBackup)
        assertEquals(listOf(0, 3, 6, 7, 8), reloaded.config(LockKind.Favorites).pattern)
        assertEquals(listOf(2, 4, 6, 8), reloaded.config(LockKind.PhotoConfigs).pattern)
        assertTrue(reloaded.config(LockKind.Hidden).acceptsPin("1234"))
        assertFalse(reloaded.config(LockKind.Hidden).acceptsPin("0000"))
        assertTrue(reloaded.config(LockKind.Delete).acceptsPin("9876"))
        assertTrue(reloaded.config(LockKind.Favorites).acceptsPattern(listOf(0, 3, 6, 7, 8)))

        val text = File(dir, FileLockStore.FILE_NAME).readText()
        assertTrue(text.contains("\"schemaVersion\": 1") || text.contains("\"schemaVersion\":1"))
        assertTrue(text.contains("1234"))
        assertFalse(text.contains("gallery.db"))
        assertFalse(text.contains("favorite_lock"))
    }

    @Test
    fun rejectsPinPatternAndBiometricWithoutBackup() {
        val dir = temp.newFolder("userdata")
        val store = FileLockStore(dir)
        assertFalse(store.set(LockKind.App, LockConfig(method = LockMethod.Pin, pin = "12")))
        assertFalse(store.set(LockKind.App, LockConfig(method = LockMethod.Pattern, pattern = listOf(0, 1, 2))))
        assertFalse(
            store.set(
                LockKind.App,
                LockConfig(method = LockMethod.Pattern, pattern = listOf(0, 0, 1, 2)),
            ),
        )
        assertFalse(
            store.set(
                LockKind.App,
                LockConfig(method = LockMethod.Biometric, pin = "1234"),
            ),
        )
        assertEquals(LockMethod.Off, store.config(LockKind.App).method)
        assertFalse(File(dir, FileLockStore.FILE_NAME).exists())
    }

    @Test
    fun corruptOrForeignFileStaysAllOffAndIsNotMigrated() {
        val dir = temp.newFolder("userdata")
        val file = File(dir, FileLockStore.FILE_NAME)
        file.writeText("not json")
        assertEquals(LockMethod.Off, FileLockStore(dir).config(LockKind.Favorites).method)

        file.writeText("""{"schemaVersion":99,"locks":{"App":{"method":"Pin","pin":"9999"}}}""")
        val wrongSchema = FileLockStore(dir)
        assertEquals(LockMethod.Off, wrongSchema.config(LockKind.App).method)
        assertNull(wrongSchema.config(LockKind.App).pin)
        assertEquals(file.readText(), File(dir, FileLockStore.FILE_NAME).readText())

        val legacy = """{"schemaVersion":1,"favorite_lock":"abcd","hash":"legacy"}"""
        file.writeText(legacy)
        val loaded = FileLockStore(dir)
        assertEquals(legacy, file.readText())
        assertEquals(LockMethod.Off, loaded.config(LockKind.Favorites).method)
        assertNull(loaded.config(LockKind.Favorites).pin)
        assertFalse(loaded.config(LockKind.Favorites).isEngaged)
    }

    @Test
    fun unknownKeysDoNotBecomeCredentials() {
        val dir = temp.newFolder("userdata")
        val file = File(dir, FileLockStore.FILE_NAME)
        file.writeText(
            """
            {
              "schemaVersion": 1,
              "favorite_lock": "old",
              "locks": {
                "Hidden": {"method": "Pin", "pin": "1234", "legacyHash": "nope"}
              }
            }
            """.trimIndent(),
        )
        val loaded = FileLockStore(dir)
        assertEquals(LockMethod.Pin, loaded.config(LockKind.Hidden).method)
        assertEquals("1234", loaded.config(LockKind.Hidden).pin)
        assertEquals(LockMethod.Off, loaded.config(LockKind.Favorites).method)
        assertNull(loaded.config(LockKind.Favorites).pin)
    }
}
