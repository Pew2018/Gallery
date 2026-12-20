package org.fossify.gallery.next.userdata

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileSearchHistoryStoreTest {
    @Test
    fun recordDeduplicatesCapsAndPersists() {
        val dir = Files.createTempDirectory("search-history-test").toFile()
        try {
            val store = FileSearchHistoryStore(dir)
            (1..10).forEach { store.record("query $it") }
            store.record("  QUERY 10  ")
            assertEquals("QUERY 10", store.state.value.first())
            assertEquals(MAX_SEARCH_HISTORY, store.state.value.size)
            assertEquals(1, store.state.value.count { it.equals("query 10", ignoreCase = true) })

            val reloaded = FileSearchHistoryStore(dir)
            assertEquals(store.state.value, reloaded.state.value)
            reloaded.clear()
            assertTrue(reloaded.state.value.isEmpty())
            assertTrue(FileSearchHistoryStore(dir).state.value.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun corruptFileFallsBackToEmpty() {
        val dir = Files.createTempDirectory("search-history-test").toFile()
        try {
            File(dir, FileSearchHistoryStore.FILE_NAME).writeText("{not json")
            assertTrue(FileSearchHistoryStore(dir).state.value.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
