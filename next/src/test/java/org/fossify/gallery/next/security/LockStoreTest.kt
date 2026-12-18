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
    fun schema2RoundTripSharesOneCredential() {
        val dir = temp.newFolder("userdata")
        val store = FileLockStore(dir)
        assertTrue(store.setCredential(LockConfig(method = LockMethod.Pin, pin = "1234")))
        assertTrue(store.setEnabled(LockKind.Hidden, true))
        assertTrue(store.setEnabled(LockKind.Delete, true))
        assertTrue(store.setEnabled(LockKind.Delete, false))

        val reloaded = FileLockStore(dir)
        assertEquals("1234", reloaded.credential.value.pin)
        assertEquals(LockMethod.Pin, reloaded.config(LockKind.Hidden).method)
        assertEquals("1234", reloaded.config(LockKind.Hidden).pin)
        assertEquals(LockMethod.Off, reloaded.config(LockKind.Delete).method)
        assertEquals(LockMethod.Off, reloaded.config(LockKind.App).method)
        assertTrue(reloaded.config(LockKind.Hidden).acceptsPin("1234"))
        assertFalse(reloaded.config(LockKind.Hidden).acceptsPin("0000"))
        assertFalse(reloaded.showMergedNote.value)

        assertTrue(
            reloaded.setCredential(
                LockConfig(
                    method = LockMethod.Biometric,
                    pattern = listOf(0, 3, 6, 7, 8),
                    biometricBackup = BackupMethod.Pattern,
                ),
            ),
        )
        assertEquals(LockMethod.Biometric, reloaded.config(LockKind.Hidden).method)
        assertEquals(listOf(0, 3, 6, 7, 8), reloaded.config(LockKind.Hidden).pattern)
        assertEquals(LockMethod.Off, reloaded.config(LockKind.Favorites).method)
        assertTrue(reloaded.config(LockKind.Hidden).acceptsPattern(listOf(0, 3, 6, 7, 8)))

        val again = FileLockStore(dir)
        assertEquals(BackupMethod.Pattern, again.credential.value.biometricBackup)
        assertEquals(listOf(0, 3, 6, 7, 8), again.config(LockKind.Hidden).pattern)
        assertEquals(LockMethod.Off, again.config(LockKind.App).method)
        assertSchema2(dir)
        val text = File(dir, FileLockStore.FILE_NAME).readText()
        assertFalse(text.contains("gallery.db"))
        assertFalse(text.contains("favorite_lock"))
    }

    @Test
    fun rejectsCredentialWithoutARealSecret() {
        val dir = temp.newFolder("userdata")
        val store = FileLockStore(dir)
        assertFalse(store.setCredential(LockConfig()))
        assertFalse(store.setCredential(LockConfig(method = LockMethod.Pin, pin = "12")))
        assertFalse(store.setCredential(LockConfig(method = LockMethod.Pattern, pattern = listOf(0, 1, 2))))
        assertFalse(
            store.setCredential(
                LockConfig(method = LockMethod.Pattern, pattern = listOf(0, 0, 1, 2)),
            ),
        )
        assertFalse(store.setCredential(LockConfig(method = LockMethod.Biometric, pin = "1234")))
        assertFalse(store.credential.value.isEngaged)
        assertFalse(File(dir, FileLockStore.FILE_NAME).exists())

        assertTrue(store.setCredential(LockConfig(method = LockMethod.Pin, pin = "1234")))
        assertFalse(store.setCredential(LockConfig(method = LockMethod.Pin, pin = "12")))
        assertEquals("1234", store.credential.value.pin)
        assertEquals("1234", FileLockStore(dir).credential.value.pin)
    }

    @Test
    fun setEnabledFailsWithoutCredentialAndClearTurnsEverySwitchOff() {
        val dir = temp.newFolder("userdata")
        val store = FileLockStore(dir)
        assertFalse(store.setEnabled(LockKind.Hidden, true))
        assertFalse(store.setEnabled(LockKind.Delete, false))
        assertTrue(LockKind.entries.all { !store.config(it).isEngaged })

        assertTrue(store.setCredential(LockConfig(method = LockMethod.Pin, pin = "1234")))
        assertTrue(store.setEnabled(LockKind.Hidden, true))
        assertTrue(store.setEnabled(LockKind.Delete, true))
        assertTrue(store.setEnabled(LockKind.App, true))
        store.clearCredential()
        assertFalse(store.credential.value.isEngaged)
        assertTrue(LockKind.entries.all { !store.config(it).isEngaged })
        assertFalse(store.setEnabled(LockKind.Hidden, true))

        val reloaded = FileLockStore(dir)
        assertFalse(reloaded.credential.value.isEngaged)
        assertTrue(LockKind.entries.all { !reloaded.config(it).isEngaged })
        assertFalse(reloaded.showMergedNote.value)
    }

    @Test
    fun schema1SameSecretsStayEnabledWithoutMergeNote() {
        val dir = temp.newFolder("userdata")
        write(
            dir,
            """
            {"schemaVersion":1,"locks":{
              "Hidden":{"method":"Pin","pin":"1234"},
              "Delete":{"method":"Pin","pin":"1234"}
            }}
            """.trimIndent(),
        )
        val loaded = FileLockStore(dir)
        assertEquals("1234", loaded.credential.value.pin)
        assertEquals(LockMethod.Pin, loaded.config(LockKind.Hidden).method)
        assertEquals("1234", loaded.config(LockKind.Delete).pin)
        assertEquals(LockMethod.Off, loaded.config(LockKind.App).method)
        assertEquals(LockMethod.Off, loaded.config(LockKind.Favorites).method)
        assertFalse(loaded.showMergedNote.value)
        assertSchema2(dir)
        val once = File(dir, FileLockStore.FILE_NAME).readText()
        FileLockStore(dir)
        assertEquals(once, File(dir, FileLockStore.FILE_NAME).readText())
    }

    @Test
    fun schema1DifferingSecretsPreferAppThenFirstEngaged() {
        val preferApp = temp.newFolder("prefer-app")
        write(
            preferApp,
            """
            {"schemaVersion":1,"locks":{
              "App":{"method":"Pin","pin":"1111"},
              "Hidden":{"method":"Pin","pin":"2222"},
              "Delete":{"method":"Pattern","pattern":[0,1,2,5]}
            }}
            """.trimIndent(),
        )
        val appFirst = FileLockStore(preferApp)
        assertEquals("1111", appFirst.credential.value.pin)
        assertEquals(LockMethod.Pin, appFirst.config(LockKind.App).method)
        assertEquals("1111", appFirst.config(LockKind.Hidden).pin)
        assertEquals("1111", appFirst.config(LockKind.Delete).pin)
        assertEquals(LockMethod.Off, appFirst.config(LockKind.ExcludedVisible).method)
        assertTrue(appFirst.config(LockKind.Delete).acceptsPin("1111"))
        assertFalse(appFirst.config(LockKind.Delete).acceptsPattern(listOf(0, 1, 2, 5)))
        assertTrue(appFirst.showMergedNote.value)
        assertSchema2(preferApp)

        appFirst.acknowledgeMergedNote()
        assertFalse(appFirst.showMergedNote.value)
        assertEquals("1111", appFirst.config(LockKind.Hidden).pin)
        assertFalse(FileLockStore(preferApp).showMergedNote.value)
        assertFalse(File(preferApp, FileLockStore.FILE_NAME).readText().contains("\"mergedFromSeparateSecrets\":true"))

        val fallback = temp.newFolder("first-engaged")
        write(
            fallback,
            """
            {"schemaVersion":1,"locks":{
              "App":{"method":"Off"},
              "Delete":{"method":"Pin","pin":"3333"},
              "Hidden":{"method":"Pin","pin":"2222"}
            }}
            """.trimIndent(),
        )
        val hiddenFirst = FileLockStore(fallback)
        assertEquals("2222", hiddenFirst.credential.value.pin)
        assertEquals(LockMethod.Pin, hiddenFirst.config(LockKind.Hidden).method)
        assertEquals("2222", hiddenFirst.config(LockKind.Delete).pin)
        assertEquals(LockMethod.Off, hiddenFirst.config(LockKind.App).method)
        assertTrue(hiddenFirst.showMergedNote.value)
    }

    @Test
    fun schema1WithoutCredentialEnablesNothing() {
        val dir = temp.newFolder("all-off")
        write(
            dir,
            """
            {"schemaVersion":1,"locks":{
              "App":{"method":"Off"},
              "Hidden":{"method":"Off"},
              "Delete":{"method":"Off"}
            }}
            """.trimIndent(),
        )
        val loaded = FileLockStore(dir)
        assertFalse(loaded.credential.value.isEngaged)
        assertTrue(LockKind.entries.all { !loaded.config(it).isEngaged })
        assertFalse(loaded.showMergedNote.value)
        assertFalse(loaded.setEnabled(LockKind.App, true))
        assertSchema2(dir)

        val invalid = temp.newFolder("invalid-only")
        write(
            invalid,
            """
            {"schemaVersion":1,"locks":{"Hidden":{"method":"Pin","pin":"12"}}}
            """.trimIndent(),
        )
        val rejected = FileLockStore(invalid)
        assertFalse(rejected.credential.value.isEngaged)
        assertTrue(LockKind.entries.all { !rejected.config(it).isEngaged })
        assertFalse(rejected.showMergedNote.value)
        assertSchema2(invalid)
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
        write(
            dir,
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
        assertFalse(loaded.showMergedNote.value)
        val text = File(dir, FileLockStore.FILE_NAME).readText()
        assertFalse(text.contains("favorite_lock"))
        assertFalse(text.contains("legacyHash"))
        assertSchema2(dir)
    }

    @Test
    fun truncatedLocksFileIsNotOverwritten() {
        val dir = temp.newFolder("userdata")
        val file = File(dir, FileLockStore.FILE_NAME)
        file.writeText("{")
        val before = file.readBytes()
        val store = FileLockStore(dir)
        assertTrue(store.isUnreadable())
        assertFalse(store.setEnabled(LockKind.Hidden, true))
        assertFalse(store.setCredential(LockConfig(method = LockMethod.Pin, pin = "1234")))
        store.clearCredential()
        assertTrue(file.readBytes().contentEquals(before))
    }

    private fun write(dir: File, text: String) {
        File(dir, FileLockStore.FILE_NAME).writeText(text)
    }

    private fun assertSchema2(dir: File) {
        val text = File(dir, FileLockStore.FILE_NAME).readText()
        assertTrue(text.contains("\"schemaVersion\":2") || text.contains("\"schemaVersion\": 2"))
        assertFalse(text.contains("\"locks\""))
    }
}
