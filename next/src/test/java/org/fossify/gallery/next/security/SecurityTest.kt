package org.fossify.gallery.next.security

import java.time.ZoneOffset
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.ContentGroupGranularity
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.browse.browseContent
import org.fossify.gallery.next.browse.itemsForDestination
import org.fossify.gallery.next.browse.presentAlbums
import org.fossify.gallery.next.browse.resolveFavorites
import org.fossify.gallery.next.browse.resolvePhotoConfig
import org.fossify.gallery.next.browse.searchMedia
import org.fossify.gallery.next.files.MediaChange
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.FavoriteState
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.PhotoSource
import org.fossify.gallery.next.userdata.PhotoSourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTest {

    @Test
    fun hiddenRevealExpiresAtFiveMinutes() {
        val start = 1_700_000_000_000L
        val duration = HIDDEN_REVEAL_DURATION_MS
        assertEquals(5L * 60L * 1000L, duration)
        assertTrue(isUnlockValid(start, start, duration))
        assertTrue(isUnlockValid(start + duration - 1, start, duration))
        assertFalse(isUnlockValid(start + duration, start, duration))
        assertFalse(isUnlockValid(start + duration + 1, start, duration))
        assertFalse(isUnlockValid(start - 1, start, duration))
        assertFalse(isUnlockValid(start, start, 0L))

        val session = UnlockSession()
        session.grant(LockKind.Hidden, start)
        assertEquals(start + duration, session.unlockUntil(LockKind.Hidden))
        assertTrue(session.isUnlocked(LockKind.Hidden, start + duration - 1))
        assertFalse(session.isUnlocked(LockKind.Hidden, start + duration))
    }

    @Test
    fun otherLocksLastForTheProcessAndDoNotRevealHidden() {
        val start = 1_700_000_000_000L
        val session = UnlockSession()
        session.grant(LockKind.App, start)
        session.grant(LockKind.Delete, start)
        assertEquals(Long.MAX_VALUE, session.unlockUntil(LockKind.App))
        assertTrue(session.isUnlocked(LockKind.App, start + 24L * 60L * 60L * 1000L))
        assertTrue(session.isUnlocked(LockKind.Delete, start + HIDDEN_REVEAL_DURATION_MS))
        assertFalse(session.isUnlocked(LockKind.Hidden, start))
        assertEquals(HIDDEN_REVEAL_DURATION_MS, unlockDurationMs(LockKind.Hidden))
        assertEquals(PROCESS_UNLOCK_DURATION_MS, unlockDurationMs(LockKind.Favorites))
    }

    @Test
    fun allLocksOff_presentAndResolveMatchPhase7() {
        val secret = item("/sdcard/Secret/a.jpg", "/sdcard/Secret")
        val visible = item("/sdcard/DCIM/b.jpg", "/sdcard/DCIM")
        val snapshot = IndexSnapshot(
            generation = 1,
            folders = listOf(
                Folder("/sdcard/Secret", "Secret", 1, secret.id, 10),
                Folder("/sdcard/DCIM", "DCIM", 1, visible.id, 10),
            ),
            items = listOf(secret, visible),
            accessLevel = AccessLevel.Media,
            complete = true,
            scannedAt = 1,
        )
        val storedHidden = setOf("/sdcard/Secret")
        val locks = locksOff()
        val reveal = shouldRevealHidden(locks.lockOf(LockKind.Hidden), unlocked = true)
        assertFalse(reveal)
        val filtered = displayHiddenPaths(storedHidden, reveal)
        assertEquals(storedHidden, filtered)

        val before = snapshot.items.map { it.id }
        assertEquals(albumPaths(snapshot, storedHidden), albumPaths(snapshot, filtered))
        assertFalse(albumPaths(snapshot, filtered).contains("/sdcard/Secret"))
        assertEquals(allIds(snapshot, storedHidden), allIds(snapshot, filtered))
        assertEquals(
            favoriteIds(snapshot, storedHidden),
            favoriteIds(snapshot, filtered),
        )
        assertEquals(
            photoIds(snapshot, storedHidden),
            photoIds(snapshot, filtered),
        )
        val plainSearch = searchMedia(
            itemsForDestination(snapshot.items, ALL_CONTENT_KEY, hiddenPaths = storedHidden),
            "b",
        )
        val securedSearch = searchMedia(
            itemsForDestination(snapshot.items, ALL_CONTENT_KEY, hiddenPaths = filtered),
            "b",
        )
        assertEquals(plainSearch.map { it.id }, securedSearch.map { it.id })
        assertEquals(before, snapshot.items.map { it.id })
        assertTrue(snapshot.items.any { it.id == secret.id })
    }

    @Test
    fun hiddenRevealShowsItemsWithoutRemovingThemFromTheSnapshot() {
        val secret = item("/sdcard/Secret/a.jpg", "/sdcard/Secret")
        val visible = item("/sdcard/DCIM/b.jpg", "/sdcard/DCIM")
        val snapshot = IndexSnapshot(
            generation = 2,
            folders = emptyList(),
            items = listOf(secret, visible),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 2,
        )
        val config = LockConfig(method = LockMethod.Pin, pin = "1234")
        assertFalse(shouldRevealHidden(config, unlocked = false))
        assertTrue(shouldRevealHidden(config, unlocked = true))
        val shown = displayHiddenPaths(setOf("/sdcard/Secret"), revealHidden = true)
        assertTrue(shown.isEmpty())
        val albums = presentAlbums(
            snapshot = snapshot,
            records = emptyMap(),
            sort = AlbumSortMode.Name,
            descending = false,
            randomSeed = 1,
            hiddenPaths = shown,
        )
        assertTrue(albums.any { it.path == "/sdcard/Secret" })
        assertEquals(listOf(secret.id, visible.id), snapshot.items.map { it.id })
        val hidden = presentAlbums(
            snapshot = snapshot,
            records = emptyMap(),
            sort = AlbumSortMode.Name,
            descending = false,
            randomSeed = 1,
            hiddenPaths = displayHiddenPaths(setOf("/sdcard/Secret"), revealHidden = false),
        )
        assertTrue(hidden.none { it.path == "/sdcard/Secret" })
        assertEquals(listOf(secret.id, visible.id), snapshot.items.map { it.id })
    }

    @Test
    fun deleteAndExcludeLocksStayOffWhenEveryLockIsOff() {
        val locks = locksOff()
        val unlocked: (LockKind) -> Boolean = { false }
        assertNull(changeBlocked(MediaChange.DeleteToRecycle(listOf("/a")), locks, unlocked))
        assertNull(changeBlocked(MediaChange.DeleteFoldersToRecycle(listOf("/a")), locks, unlocked))
        assertNull(changeBlocked(MediaChange.DeleteEmptyFolders(listOf("/a")), locks, unlocked))
        assertNull(changeBlocked(MediaChange.Exclude(listOf("/a")), locks, unlocked))
        assertNull(changeBlocked(MediaChange.EmptyRecycle, locks, unlocked))
        assertNull(changeBlocked(MediaChange.Unhide(listOf("/a")), locks, unlocked))
        assertFalse(accessBlocked(locks.lockOf(LockKind.App), unlocked = false))
        assertFalse(accessBlocked(locks.lockOf(LockKind.Favorites), unlocked = false))
        assertFalse(accessBlocked(locks.lockOf(LockKind.PhotoConfigs), unlocked = false))
    }

    @Test
    fun deleteLockBlocksOnlyDeleteChangesUntilUnlocked() {
        val locks = locksOff().toMutableMap()
        locks[LockKind.Delete] = LockConfig(method = LockMethod.Pin, pin = "1234")
        val locked: (LockKind) -> Boolean = { false }
        assertEquals(
            LockKind.Delete,
            changeBlocked(MediaChange.DeleteToRecycle(listOf("/a")), locks, locked),
        )
        assertEquals(
            LockKind.Delete,
            changeBlocked(MediaChange.DeletePermanently(listOf("/a")), locks, locked),
        )
        assertEquals(
            LockKind.Delete,
            changeBlocked(MediaChange.DeleteFoldersToRecycle(listOf("/a")), locks, locked),
        )
        assertEquals(
            LockKind.Delete,
            changeBlocked(MediaChange.DeleteEmptyFolders(listOf("/a")), locks, locked),
        )
        assertNull(changeBlocked(MediaChange.EmptyRecycle, locks, locked))
        assertNull(changeBlocked(MediaChange.Copy(listOf("/a"), "/b"), locks, locked))
        assertNull(changeBlocked(MediaChange.Hide(listOf("/a")), locks, locked))
        val open: (LockKind) -> Boolean = { it == LockKind.Delete }
        assertNull(changeBlocked(MediaChange.DeleteToRecycle(listOf("/a")), locks, open))
        assertNull(changeBlocked(MediaChange.DeletePermanently(listOf("/a")), locks, open))
    }

    @Test
    fun hiddenLockBlocksUnhideOnlyUntilUnlocked() {
        val locks = locksOff().toMutableMap()
        locks[LockKind.Hidden] = LockConfig(method = LockMethod.Pin, pin = "1234")
        val locked: (LockKind) -> Boolean = { false }
        assertEquals(
            LockKind.Hidden,
            changeBlocked(MediaChange.Unhide(listOf("/sdcard/Secret")), locks, locked),
        )
        assertNull(changeBlocked(MediaChange.Hide(listOf("/sdcard/Visible")), locks, locked))
        assertNull(
            changeBlocked(MediaChange.Unhide(listOf("/sdcard/Secret")), locks) { it == LockKind.Hidden },
        )
        assertNull(changeBlocked(MediaChange.Unhide(listOf("/sdcard/Secret")), locksOff(), locked))
    }

    @Test
    fun excludedLockBlocksExcludeChangesOnly() {
        val locks = locksOff().toMutableMap()
        locks[LockKind.ExcludedVisible] = LockConfig(method = LockMethod.Pattern, pattern = listOf(0, 1, 2, 5))
        val locked: (LockKind) -> Boolean = { false }
        assertEquals(
            LockKind.ExcludedVisible,
            changeBlocked(MediaChange.Exclude(listOf("/sdcard/X")), locks, locked),
        )
        assertEquals(
            LockKind.ExcludedVisible,
            changeBlocked(MediaChange.Unexclude(listOf("/sdcard/X")), locks, locked),
        )
        assertNull(changeBlocked(MediaChange.DeleteToRecycle(listOf("/a")), locks, locked))
    }

    private fun albumPaths(snapshot: IndexSnapshot, hidden: Set<String>): List<String> =
        presentAlbums(
            snapshot = snapshot,
            records = emptyMap(),
            sort = AlbumSortMode.Name,
            descending = false,
            randomSeed = 1,
            hiddenPaths = hidden,
        ).map { it.path }

    private fun allIds(snapshot: IndexSnapshot, hidden: Set<String>): List<String> =
        browseContent(
            allItems = snapshot.items,
            folderKey = ALL_CONTENT_KEY,
            kinds = emptySet(),
            sort = ContentSortMode.Name,
            descending = false,
            randomSeed = 1,
            groupGranularity = ContentGroupGranularity.None,
            showCount = false,
            zoneId = ZoneOffset.UTC,
            hiddenPaths = hidden,
        ).flatItems.map { it.id }

    private fun favoriteIds(snapshot: IndexSnapshot, hidden: Set<String>): List<String> {
        val resolved = resolveFavorites(
            snapshot = snapshot,
            favorites = FavoriteState(
                files = setOf("/sdcard/Secret/a.jpg", "/sdcard/DCIM/b.jpg"),
                folders = setOf("/sdcard/Secret", "/sdcard/DCIM"),
            ),
            hiddenPaths = hidden,
        )
        return resolved.files.map { it.id } + resolved.folders.map { it.path }
    }

    private fun photoIds(snapshot: IndexSnapshot, hidden: Set<String>): List<String> {
        val config = PhotoConfig(
            id = "p",
            name = "照片",
            sources = listOf(
                PhotoSource(PhotoSourceKind.Folder, "/sdcard/DCIM"),
                PhotoSource(PhotoSourceKind.Folder, "/sdcard/Secret"),
                PhotoSource(PhotoSourceKind.FavoritedFiles),
            ),
        )
        return resolvePhotoConfig(
            config = config,
            snapshot = snapshot,
            favoriteFilePaths = setOf("/sdcard/Secret/a.jpg", "/sdcard/DCIM/b.jpg"),
            hiddenPaths = hidden,
        ).items.map { it.id }
    }

    private fun item(id: String, folder: String) = MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = folder,
        mime = "image/jpeg",
        kind = MediaKind.Image,
        sizeBytes = 10,
        modifiedAt = 10,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
