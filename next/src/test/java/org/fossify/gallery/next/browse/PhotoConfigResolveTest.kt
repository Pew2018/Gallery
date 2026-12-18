package org.fossify.gallery.next.browse

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.FavoriteState
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.PhotoSource
import org.fossify.gallery.next.userdata.PhotoSourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoConfigResolveTest {

    @Test
    fun overlapBetweenFolderAndFavoritesIsDeduped() {
        val shared = item("/sdcard/A/a.jpg", "/sdcard/A")
        val onlyFolder = item("/sdcard/A/b.jpg", "/sdcard/A")
        val onlyFavorite = item("/sdcard/B/c.jpg", "/sdcard/B")
        val snapshot = snapshot(
            items = listOf(shared, onlyFolder, onlyFavorite),
            folders = listOf(folder("/sdcard/A"), folder("/sdcard/B")),
        )
        val config = PhotoConfig(
            id = "mix",
            name = "混合",
            sources = listOf(
                PhotoSource(kind = PhotoSourceKind.Folder, path = "/sdcard/A"),
                PhotoSource(kind = PhotoSourceKind.FavoritedFiles),
            ),
        )
        val resolved = resolvePhotoConfig(
            config = config,
            snapshot = snapshot,
            favoriteFilePaths = setOf("/sdcard/A/a.jpg", "/sdcard/B/c.jpg"),
        )
        assertEquals(
            listOf("/sdcard/A/a.jpg", "/sdcard/A/b.jpg", "/sdcard/B/c.jpg"),
            resolved.items.map { it.id },
        )
        assertEquals(resolved.items.map { it.id }.distinct(), resolved.items.map { it.id })
        assertEquals(config, resolved.config)
    }

    @Test
    fun protectedHiddenUntilPhotoConfigsUnlocked() {
        val item = item("/sdcard/A/a.jpg", "/sdcard/A")
        val snapshot = snapshot(items = listOf(item), folders = listOf(folder("/sdcard/A")))
        val config = PhotoConfig(
            id = "p",
            name = "受保护",
            sources = listOf(
                PhotoSource(kind = PhotoSourceKind.Folder, path = "/sdcard/A", protected = true),
            ),
        )
        val locked = resolvePhotoConfig(
            config = config,
            snapshot = snapshot,
            favoriteFilePaths = emptySet(),
            photoConfigsUnlocked = false,
        )
        assertEquals(SourceStatus.Protected, locked.sources.single().status)
        assertTrue(locked.items.isEmpty())

        val unlocked = resolvePhotoConfig(
            config = config,
            snapshot = snapshot,
            favoriteFilePaths = emptySet(),
            photoConfigsUnlocked = true,
        )
        assertEquals(SourceStatus.Available, unlocked.sources.single().status)
        assertEquals(listOf("/sdcard/A/a.jpg"), unlocked.items.map { it.id })
    }

    @Test
    fun missingSourceKeepsConfig() {
        val kept = item("/sdcard/A/a.jpg", "/sdcard/A")
        val snapshot = snapshot(
            items = listOf(kept),
            folders = listOf(folder("/sdcard/A")),
        )
        val config = PhotoConfig(
            id = "keep",
            name = "仍保留",
            sources = listOf(
                PhotoSource(kind = PhotoSourceKind.Folder, path = "/sdcard/Missing"),
                PhotoSource(kind = PhotoSourceKind.Folder, path = "/sdcard/A"),
            ),
        )
        val resolved = resolvePhotoConfig(
            config = config,
            snapshot = snapshot,
            favoriteFilePaths = emptySet(),
        )
        assertEquals(config, resolved.config)
        assertEquals(config.sources, resolved.sources.map { it.source })
        assertEquals(SourceStatus.Unavailable, resolved.sources[0].status)
        assertEquals(SourceStatus.Available, resolved.sources[1].status)
        assertEquals(listOf("/sdcard/A/a.jpg"), resolved.items.map { it.id })
        assertTrue(resolved.sources.none { it.status == SourceStatus.Available && it.source.path == "/sdcard/Missing" })
    }

    @Test
    fun ignoredMissingFavoriteIsHiddenUntilItExistsAgain() {
        val present = item("/sdcard/A/a.jpg", "/sdcard/A")
        val missing = "/sdcard/Missing/gone.jpg"
        val missingFolder = "/sdcard/MissingAlbum"
        val hidden = resolveFavorites(
            snapshot = snapshot(items = listOf(present), folders = listOf(folder("/sdcard/A"))),
            favorites = FavoriteState(
                files = setOf("/sdcard/A/a.jpg", missing),
                folders = setOf("/sdcard/A", missingFolder),
                ignoredUnavailable = setOf(missing, missingFolder),
            ),
        )
        assertEquals(listOf("/sdcard/A/a.jpg"), hidden.files.map { it.id })
        assertEquals(listOf("/sdcard/A"), hidden.folders.map { it.path })
        assertTrue(hidden.unavailableFiles.isEmpty())
        assertTrue(hidden.unavailableFolders.isEmpty())

        val returned = item(missing, "/sdcard/Missing")
        val visible = resolveFavorites(
            snapshot = snapshot(
                items = listOf(present, returned),
                folders = listOf(folder("/sdcard/A"), folder(missingFolder)),
            ),
            favorites = FavoriteState(
                files = setOf("/sdcard/A/a.jpg", missing),
                folders = setOf("/sdcard/A", missingFolder),
                ignoredUnavailable = setOf(missing, missingFolder),
            ),
        )
        assertEquals(listOf("/sdcard/A/a.jpg", missing), visible.files.map { it.id })
        assertEquals(listOf("/sdcard/A", missingFolder), visible.folders.map { it.path })
        assertTrue(visible.unavailableFiles.isEmpty())
        assertTrue(visible.unavailableFolders.isEmpty())
    }

    private fun item(id: String, folderPath: String) = MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = folderPath,
        mime = "image/jpeg",
        kind = MediaKind.Image,
        sizeBytes = 1L,
        modifiedAt = 0L,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )

    private fun folder(path: String) = Folder(
        path = path,
        name = path.substringAfterLast('/'),
        count = 1,
        coverPath = null,
        modifiedAt = 0L,
    )

    private fun snapshot(items: List<MediaItem>, folders: List<Folder>) = IndexSnapshot(
        generation = 1L,
        folders = folders,
        items = items,
        accessLevel = AccessLevel.Media,
        complete = true,
        scannedAt = 0L,
    )
}
