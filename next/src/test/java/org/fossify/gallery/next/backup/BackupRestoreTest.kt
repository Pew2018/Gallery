package org.fossify.gallery.next.backup

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.fossify.gallery.next.security.FileLockStore
import org.fossify.gallery.next.security.LockConfig
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.LockMethod
import org.fossify.gallery.next.userdata.FileFavoriteStore
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.fossify.gallery.next.userdata.FilePhotoConfigStore
import org.fossify.gallery.next.userdata.PhotoConfigDraft
import org.fossify.gallery.next.userdata.PhotoSource
import org.fossify.gallery.next.userdata.PhotoSourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupRestoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun corruptedZipLeavesFolderCountUnchanged() {
        val dir = temp.newFolder("userdata")
        val store = FileFolderUserStore(dir)
        store.setPinned("/sdcard/A", true)
        store.setPinned("/sdcard/B", true)
        val before = File(dir, FileFolderUserStore.FILE_NAME).readText()
        val countBefore = FileFolderUserStore(dir).state.value.folders.size
        assertEquals(2, countBefore)

        val corrupt = restoreBackup(dir, byteArrayOf(0x00, 0x01, 0x02, 0x03))
        assertTrue(corrupt is RestoreResult.Failure)
        assertEquals(countBefore, FileFolderUserStore(dir).state.value.folders.size)
        assertEquals(before, File(dir, FileFolderUserStore.FILE_NAME).readText())
        assertTrue(FileFolderUserStore(dir).record("/sdcard/A").pinned)
        assertTrue(FileFolderUserStore(dir).record("/sdcard/B").pinned)
        assertFalse(File(dir.parentFile, "userdata.restore-staging").exists())
        assertFalse(File(dir.parentFile, "userdata.restore-previous").exists())

        val brokenJson = rawZip(
            mapOf(FileFolderUserStore.FILE_NAME to "{not json".toByteArray()),
        )
        val invalid = restoreBackup(dir, brokenJson)
        assertTrue(invalid is RestoreResult.Failure)
        assertEquals(countBefore, FileFolderUserStore(dir).state.value.folders.size)
        assertEquals(before, File(dir, FileFolderUserStore.FILE_NAME).readText())
    }

    @Test
    fun backupZipHasNoLegacyDatabaseCopy() {
        val dir = temp.newFolder("userdata")
        val marker = byteArrayOf(9, 9, 9, 9)
        File(dir, LEGACY_DATABASE_NAME).writeBytes(marker)
        File(dir.parentFile, LEGACY_DATABASE_NAME).writeBytes(marker)
        FileFolderUserStore(dir).setPinned("/sdcard/A", true)
        val empty = emptyPreferenceDumpJson()
        val zip = buildUserBackupZip(dir, empty, empty, empty)
        val entries = parseZipEntries(zip)
        assertTrue(entries.keys.none { isForbiddenBackupName(it) })
        assertFalse(entries.containsKey(LEGACY_DATABASE_NAME))
        assertTrue(entries.values.none { it.contentEquals(marker) })
        assertEquals(ALLOWED_BACKUP_ENTRIES, entries.keys)
        assertTrue(
            runCatching { buildBackupZip(mapOf(LEGACY_DATABASE_NAME to marker)) }.isFailure,
        )
    }

    @Test
    fun zipContainingLegacyDatabaseLeavesFolderCountUnchanged() {
        val dir = temp.newFolder("userdata")
        val store = FileFolderUserStore(dir)
        store.setPinned("/sdcard/A", true)
        store.setPinned("/sdcard/B", true)
        val before = File(dir, FileFolderUserStore.FILE_NAME).readBytes()
        val poisoned = rawZip(
            mapOf(
                FileFolderUserStore.FILE_NAME to before,
                LEGACY_DATABASE_NAME to byteArrayOf(1, 2, 3, 4),
            ),
        )
        val result = restoreBackup(dir, poisoned)
        assertTrue(result is RestoreResult.Failure)
        assertEquals(2, FileFolderUserStore(dir).state.value.folders.size)
        assertTrue(File(dir, FileFolderUserStore.FILE_NAME).readBytes().contentEquals(before))
        assertFalse(File(dir, LEGACY_DATABASE_NAME).exists())
    }

    @Test
    fun preferenceFailureRollsBackFolderCount() {
        val dir = temp.newFolder("userdata")
        val store = FileFolderUserStore(dir)
        store.setPinned("/sdcard/A", true)
        store.setPinned("/sdcard/B", true)
        val empty = emptyPreferenceDumpJson()
        val zip = buildUserBackupZip(dir, empty, empty, empty)
        store.setPinned("/sdcard/C", true)
        assertEquals(3, FileFolderUserStore(dir).state.value.folders.size)

        val result = restoreBackup(dir, zip) { throw IllegalStateException("preference failed") }
        assertTrue(result is RestoreResult.Failure)
        val reloaded = FileFolderUserStore(dir)
        assertEquals(3, reloaded.state.value.folders.size)
        assertTrue(reloaded.record("/sdcard/C").pinned)
        assertFalse(File(dir.parentFile, "userdata.restore-staging").exists())
        assertFalse(File(dir.parentFile, "userdata.restore-previous").exists())
    }

    @Test
    fun restoreReplacesUserTablesAndPreviewCountsThem() {
        val dir = temp.newFolder("userdata")
        val folders = FileFolderUserStore(dir)
        folders.setPinned("/sdcard/A", true)
        folders.setPinned("/sdcard/B", true)
        val favorites = FileFavoriteStore(dir)
        favorites.setFile("/sdcard/A/a.jpg", true)
        favorites.setFolder("/sdcard/B", true)
        val photos = FilePhotoConfigStore(dir)
        val saved = photos.save(
            PhotoConfigDraft(
                id = "cfg-1",
                name = "旅行",
                sources = listOf(PhotoSource(kind = PhotoSourceKind.Folder, path = "/sdcard/A")),
            ),
        )
        assertEquals("cfg-1", saved?.id)
        val locks = FileLockStore(dir)
        assertTrue(locks.setCredential(LockConfig(method = LockMethod.Pin, pin = "1234")))
        assertTrue(locks.setEnabled(LockKind.Delete, true))
        val empty = emptyPreferenceDumpJson()
        val zip = buildUserBackupZip(dir, empty, empty, empty)
        val preview = previewBackup(zip)
        assertEquals(2, preview.folderCount)
        assertEquals(1, preview.fileFavoriteCount)
        assertEquals(1, preview.folderFavoriteCount)
        assertEquals(1, preview.photoConfigCount)
        assertTrue(preview.includesLocks)
        assertTrue(preview.includesAppSettings)
        assertEquals(0, preview.albumHomeKeys)

        folders.setPinned("/sdcard/A", false)
        folders.setPinned("/sdcard/C", true)
        favorites.setFile("/sdcard/A/a.jpg", false)
        favorites.setFile("/sdcard/C/c.jpg", true)
        photos.delete("cfg-1")
        FileLockStore(dir).clearCredential()

        val result = restoreBackup(dir, zip)
        assertTrue(result is RestoreResult.Success)
        val foldersAgain = FileFolderUserStore(dir)
        assertEquals(2, foldersAgain.state.value.folders.size)
        assertTrue(foldersAgain.record("/sdcard/A").pinned)
        assertFalse(foldersAgain.record("/sdcard/C").pinned)
        val favoritesAgain = FileFavoriteStore(dir)
        assertTrue(favoritesAgain.isFileFavorite("/sdcard/A/a.jpg"))
        assertFalse(favoritesAgain.isFileFavorite("/sdcard/C/c.jpg"))
        assertTrue(favoritesAgain.isFolderFavorite("/sdcard/B"))
        assertEquals("旅行", FilePhotoConfigStore(dir).get("cfg-1")?.name)
        assertEquals(LockMethod.Pin, FileLockStore(dir).config(LockKind.Delete).method)
        assertEquals("1234", FileLockStore(dir).credential.value.pin)
    }

    @Test
    fun schema1LockBackupImports() {
        val schema1 = """
            {"schemaVersion":1,"locks":{"App":{"method":"Pin","pin":"9999"},"Delete":{"method":"Pin","pin":"1234"}}}
        """.trimIndent()
        val zip = rawZip(mapOf(FileLockStore.FILE_NAME to schema1.toByteArray()))
        val preview = previewBackup(zip)
        assertTrue(preview.includesLocks)
        val dir = temp.newFolder("userdata")
        val result = restoreBackup(dir, zip)
        assertTrue(result is RestoreResult.Success)
        val restored = File(dir, FileLockStore.FILE_NAME).readText()
        assertTrue(restored.contains("\"schemaVersion\":1") || restored.contains("\"schemaVersion\": 1"))
        val store = FileLockStore(dir)
        assertEquals("9999", store.credential.value.pin)
        assertEquals(LockMethod.Pin, store.config(LockKind.Delete).method)
        assertEquals("9999", store.config(LockKind.Delete).pin)
        assertEquals(LockMethod.Off, store.config(LockKind.Hidden).method)
        assertTrue(store.showMergedNote.value)
        val migrated = File(dir, FileLockStore.FILE_NAME).readText()
        assertTrue(migrated.contains("\"schemaVersion\":2") || migrated.contains("\"schemaVersion\": 2"))
    }

    @Test
    fun foreignLockSchemaBackupIsRejected() {
        val dir = temp.newFolder("userdata")
        val zip = rawZip(
            mapOf(FileLockStore.FILE_NAME to """{"schemaVersion":99,"locks":{}}""".toByteArray()),
        )
        assertTrue(runCatching { previewBackup(zip) }.isFailure)
        val result = restoreBackup(dir, zip)
        assertTrue(result is RestoreResult.Failure)
        assertFalse(File(dir, FileLockStore.FILE_NAME).exists())
    }

    @Test
    fun clearThumbnailCacheIsNoOpWhenMissingAndDeletesOnlyThumbs() {
        val files = temp.newFolder("files")
        val user = File(files, "userdata").also { it.mkdirs() }
        File(user, "folders.json").writeText("keep")
        assertEquals(0, clearThumbnailCache(files).removedFiles)
        assertTrue(File(user, "folders.json").isFile)

        val thumbs = File(files, THUMB_CACHE_DIR_NAME).also { it.mkdirs() }
        File(thumbs, "a.jpg").writeBytes(byteArrayOf(1))
        File(thumbs, "nested").mkdirs()
        File(thumbs, "nested/b.jpg").writeBytes(byteArrayOf(2))
        assertEquals(2, clearThumbnailCache(files).removedFiles)
        assertFalse(thumbs.exists())
        assertEquals("keep", File(user, "folders.json").readText())

        File(files, THUMB_CACHE_DIR_NAME).writeText("not-a-dir")
        assertEquals(0, clearThumbnailCache(files).removedFiles)
        assertTrue(File(files, THUMB_CACHE_DIR_NAME).isFile)
    }

    @Test
    fun diagnosticsZipSkipsLegacyDatabase() {
        val logs = temp.newFolder("logs")
        File(logs, "app.txt").writeText("hello")
        File(logs, LEGACY_DATABASE_NAME).writeBytes(byteArrayOf(7, 7, 7))
        val zip = buildDiagnosticsZip(mapOf("versionName" to "0.1.0"), logs)
        val entries = parseNamedZip(zip)
        assertTrue(entries.keys.none { isForbiddenBackupName(it) })
        assertEquals("hello", entries.getValue("logs/app.txt").toString(Charsets.UTF_8))
        assertTrue(entries.getValue("versions.txt").toString(Charsets.UTF_8).contains("versionName=0.1.0"))
        assertTrue(entries.values.none { it.contentEquals(byteArrayOf(7, 7, 7)) })
    }

    private fun rawZip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun parseNamedZip(bytes: ByteArray): Map<String, ByteArray> {
        val scratch = File.createTempFile("diag", ".zip", temp.root)
        scratch.writeBytes(bytes)
        return java.util.zip.ZipFile(scratch).use { zip ->
            val out = linkedMapOf<String, ByteArray>()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                out[entry.name] = zip.getInputStream(entry).use { it.readBytes() }
            }
            out
        }
    }
}
