package org.fossify.gallery.helpers

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Static wiring checks for audit stages that are awkward to drive through full Activities. */
class AuditFixSourceWiringTest {
    private val source = File("src/main/kotlin/org/fossify/gallery")

    @Test fun videoReadyGuardsMatchAdjacentListenerCallbacks() {
        val text = source.resolve("fragments/VideoFragment.kt").readText()
        assertTrue(text.contains("mExoPlayer === listenerPlayer && view != null"))
        assertTrue(text.contains("videoPrepared(listenerPlayer)"))
        assertTrue(text.contains("if (isAdded && view != null)"))
        assertFalse(
            Regex("""STATE_READY\s*->\s*videoPrepared\(\)""").containsMatchIn(text),
        )
    }

    @Test fun externalVideoIntentLaunchesOnMainThread() {
        val text = source.resolve("activities/ViewPagerActivity.kt").readText()
        val function = text.substringAfter("override fun launchViewVideoIntent(path: String)")
            .substringBefore("private fun checkSystemUI()")
        assertTrue(function.contains("ensureBackgroundThread"))
        assertTrue(function.contains("runOnUiThread"))
        assertTrue(function.contains("if (isFinishing || isDestroyed) return@runOnUiThread"))
        assertTrue(function.indexOf("runOnUiThread") < function.indexOf("startActivityForResult"))
        assertTrue(function.indexOf("runOnUiThread") < function.indexOf("toast("))
    }

    @Test fun cancelledSharedReturnAbortsBeforeAnotherClose() {
        val text = source.resolve("activities/ViewPagerActivity.kt").readText()
        assertTrue(text.contains("transitionSession.abortCancelledReturn(operation)"))
        assertTrue(text.contains("returnLeases.releaseAll()"))
    }

    @Test fun homeFastScrollerAppliesBottomInsets() {
        val text = source.resolve("activities/MainActivity.kt").readText()
        val function = text.substringAfter("private fun styleFastScroller()")
            .substringBefore("private fun checkInvalidDirectories")
        assertTrue(function.contains("applyGalleryBottomInsets"))
        assertTrue(function.contains("installGalleryTouchHandling"))
    }

    @Test fun pickerTouchHandlingIsThumbOnly() {
        val text = source.resolve("helpers/OxygenFastScroller.kt").readText()
        val function = text.substringAfter("fun installPickerTouchHandling")
            .substringBefore("private class PickerScrollState")
        assertTrue(function.contains("thumb.setOnTouchListener(listener)"))
        assertTrue(function.contains("track.setOnTouchListener { _, _ -> false }"))
        assertTrue(function.contains("if (!state.canScroll()) return@OnTouchListener false"))
        assertFalse(function.contains("track.setOnTouchListener(listener)"))
    }

    @Test fun videoChromeRestoresAfterSharedEntryOnNeighborPages() {
        val text = source.resolve("fragments/VideoFragment.kt").readText()
        assertTrue(text.contains("restoreIdleVideoChrome()"))
        assertTrue(text.contains("fun finishSharedTransition()"))
        val finish = text.substringAfter("fun finishSharedTransition()").substringBefore("fun setSharedChromeAlpha")
        assertTrue(finish.contains("restoreIdleVideoChrome()"))
        val visibility = text.substringAfter("override fun setMenuVisibility(menuVisible: Boolean)")
            .substringBefore("override fun onConfigurationChanged")
        assertTrue(visibility.contains("restoreIdleVideoChrome()"))
    }

    /** Favorites is a path list: it must not own a whole-library metadata index. */
    @Test fun favoritesAlbumReadsNoWholeLibraryMetadataIndex() {
        val text = source.resolve("asynctasks/GetMediaAsynctask.kt").readText()
        val lastModifieds = text.substringAfter("val lastModifieds = ").substringBefore("val dateTakens = when")
        assertTrue(lastModifieds.contains("&& showAll"))
        assertFalse(lastModifieds.contains("!mPath.startsWith('/')"))
        assertFalse(lastModifieds.contains("getFolderLastModifieds"))
        assertTrue(lastModifieds.contains("mediaFetcher.getLastModifieds()"))
        val dateTakens = text.substringAfter("val dateTakens = when")
            .substringBefore("val access = if (progressivePage)")
        assertTrue(dateTakens.contains("else -> mediaFetcher.getCustomDateTakenOverrides()"))
        assertFalse(dateTakens.contains("else -> mediaFetcher.getDateTakens()"))
        // The recycle bin keeps its saved-directory date arm untouched.
        assertTrue(dateTakens.contains("!showAll && mPath.startsWith('/') -> mediaFetcher.getFolderDateTakens(mPath)"))
    }

    /** The album and the viewer both read their favorites from one bounded path query. */
    @Test fun favoritesAreReadThroughTheBoundedPathQuery() {
        val text = source.resolve("helpers/MediaFetcher.kt").readText()
        val block = text.substringAfter("if (curPath == FAVORITES && isRPlus())")
            .substringBefore("} else if (scopedFolder) {")
        assertFalse(block.contains("isExternalStorageManager()"))
        assertFalse(block.contains("getAndroid11FolderMedia"))
        assertTrue(block.contains("getIndexedMedia("))
        assertTrue(block.contains("emptySet(), favoritePaths.toSet()"))
        assertTrue(block.contains("FavoriteMediaSizeReconciler.apply"))
        assertTrue(block.contains("FavoriteMediaLoadPolicy.mergeByPath"))
    }

    @Test fun cachedFavoritesAreAlsoReadByAllowedPath() {
        val text = source.resolve("extensions/Context.kt").readText()
        val cache = text.substringAfter("fun Context.getCachedMedia(")
        val block = cache.substringAfter("if (path == FAVORITES) {").substringBefore("if (path == RECYCLE_BIN) {")
        assertTrue(block.contains("getCachedFavoriteMedia()"))
        assertTrue(block.contains("getCachedMediaFromFiles("))
        assertTrue(block.contains("chunked(400)"))
        assertTrue(block.contains("FavoriteMediaLoadPolicy.mergeByPath"))
        assertTrue(block.contains("item.path in allowedFavoritePaths"))
        assertTrue(block.contains("it.locks.isEmpty()"))
    }

    /** The grid preview is validated and published before the scan can be cancelled. */
    @Test fun favoritesGridPreviewIsValidatedBeforePublication() {
        val text = source.resolve("activities/MediaActivity.kt").readText()
        val preview = text.substringAfter("onFavoritePreview = favoritesPreview@{")
            .substringBefore("onScanCancelled = {")
        assertTrue(preview.contains("mediaLoadRequests.isCurrent(request)"))
        assertTrue(preview.contains("scanGeneration != mediaScanGeneration"))
        assertTrue(preview.contains("requestedFolder != mPath"))
        assertTrue(preview.contains("FavoriteAccessPolicy.validateViewerPreview("))
        assertTrue(preview.contains("gotMedia(ArrayList<ThumbnailItem>(authorized.items), true, request)"))
        // The final scan still owns completion and relationship retention.
        assertTrue(text.contains("gotMedia(scannedMedia, false, request)"))
    }

    /** A blanked locked card, or a scan that could not read favorites, must not persist 0. */
    @Test fun favoritesAlbumCardIsOnlyZeroedWhenTheAlbumIsVerifiedEmpty() {
        val text = source.resolve("activities/MainActivity.kt").readText()
        val permissionBlock = text.substringAfter("if (directory.path == FAVORITES && config.isFavoritePasswordProtectionOn) {")
            .substringBefore("setupAdapter(dirs, sortDirs = true, scanRequest = scanRequest)")
        assertTrue(permissionBlock.contains("directory.mediaCnt = 0"))
        assertFalse(permissionBlock.contains("updateDBDirectory"))

        val lockedBlocks = text.split("if (config.isFavoritePasswordProtectionOn || config.isFolderProtected(FAVORITES)) {")
            .drop(1)
            .map { it.substringBefore("setupAdapter(dirs, sortDirs = true, scanRequest = scanRequest)") }
            .filter { it.contains("directory.mediaCnt = 0") }
        assertEquals(1, lockedBlocks.size)
        assertFalse(lockedBlocks.first().contains("updateDBDirectory"))

        val emptyFavorites = text.substringAfter("if (directory.areFavorites()) {").substringBefore("} else directory")
        assertTrue(emptyFavorites.contains("favoritePaths.isNotEmpty()"))
        assertTrue(emptyFavorites.contains("isCurrentDirectoryScan(scanRequest)"))
        assertTrue(emptyFavorites.contains("continue"))
        assertTrue(text.contains(
            "if (directory.path == FAVORITES && pathsForCard.isEmpty() && favoritePaths.isNotEmpty()) continue"
        ))
    }

    /** A virtual album has no folder to measure; its count must not wait for the scan's end. */
    @Test fun virtualAlbumCountsSurviveACancelledHomeScan() {
        val main = source.resolve("activities/MainActivity.kt").readText()
        val gotDirectories = main.substringAfter("private fun gotDirectories(")
            .substringBefore("private fun setupAdapter(")

        // Seeded before the first publication, so an already-cancelled scan still shows a number.
        val seedIndex = gotDirectories.indexOf("VirtualAlbumCounts.repair(")
        val publishIndex = gotDirectories.indexOf("setupAdapter(dirs, sortDirs = true, scanRequest = scanRequest)")
        assertTrue("the card count must be seeded from the album table", seedIndex > 0)
        assertTrue("the seed must run before the first publication", seedIndex < publishIndex)

        // Virtual entries are scanned first and publish as soon as they are computed.
        assertTrue(gotDirectories.contains("val scanOrder = ArrayList<Int>(dirs.size)"))
        assertTrue(gotDirectories.contains("for (index in scanOrder) {"))
        assertTrue(gotDirectories.contains("val lastVirtualPosition = scanOrder.lastOrNull"))
        assertTrue(gotDirectories.contains("if (index == lastVirtualPosition) {"))

        val recovery = source.resolve("helpers/GalleryRefreshRecovery.kt").readText()
        assertTrue(recovery.contains("object VirtualAlbumCounts"))
        assertTrue(recovery.contains("context.favoritesDB.getFavoritesCount()"))
        assertTrue(recovery.contains("context.mediaDB.getDeletedMediaCount()"))
        // A verified count from a completed scan must never be replaced by the table count.
        assertTrue(recovery.contains("if (counter <= 0 || mediaCnt > 0) return"))
    }

    /** The recycle bin card is synthesized on demand, so its first count write has no row. */
    @Test fun virtualAlbumCountWriteUpserts() {
        val text = source.resolve("extensions/Context.kt").readText()
        val updater = text.substringAfter("fun Context.updateDBDirectory(directory: Directory) {")
            .substringBefore("fun Context.getOTGFolderChildren")
        assertTrue(updater.contains(
            "if (directoryDB.update(directory) == 0) directoryDB.insert(directory)"
        ))
    }
}
