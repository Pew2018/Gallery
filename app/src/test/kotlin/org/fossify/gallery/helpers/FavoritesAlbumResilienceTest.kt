package org.fossify.gallery.helpers

import android.Manifest
import android.app.Application
import org.fossify.commons.extensions.getSharedPrefs
import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.asynctasks.GetMediaAsynctask
import org.fossify.gallery.databases.GalleryDatabase
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.getCachedMedia
import org.fossify.gallery.extensions.getFavoritePaths
import org.fossify.gallery.extensions.favoritesDB
import org.fossify.gallery.extensions.mediaDB
import org.fossify.gallery.models.Favorite
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The favorites virtual album must never collapse to "no favorites" because the
 * relationship snapshot or the scan worker could not be read.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class FavoritesAlbumResilienceTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private lateinit var root: File
    private val dbExecutor = Executors.newSingleThreadExecutor()

    @Before fun setup() {
        GalleryDatabase.destroyInstance()
        context.getSharedPrefs().edit().clear().commit()
        Shadows.shadowOf(context).grantPermissions(
            Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        context.config.filterMedia = TYPE_IMAGES
        root = Files.createTempDirectory("favorites-resilience").toFile()
    }

    @After fun cleanup() {
        dbExecutor.shutdownNow()
        root.deleteRecursively()
        GalleryDatabase.destroyInstance()
    }

    private fun photo(name: String) = File(root, name).apply { writeBytes(byteArrayOf(1, 2)) }

    private fun seedFavorites(paths: List<String>) = dbExecutor.submit {
        context.favoritesDB.clearFavorites()
        context.favoritesDB.insertAll(paths.map { Favorite(null, it, File(it).name, root.path) })
    }.get(5, TimeUnit.SECONDS)

    /** Room refuses main-thread reads, so every scan runs on its own worker like production. */
    private fun runScan(interruptWorker: Boolean = false): Pair<Int, GalleryScanState?> {
        var result: Pair<Int, GalleryScanState?> = -1 to null
        var flagClearedOnExit = false
        val worker = Thread {
            if (interruptWorker) Thread.currentThread().interrupt()
            val task = favoritesScan()
            val media = scan(task)
            result = media.size to task.scanResult.state
            flagClearedOnExit = !Thread.currentThread().isInterrupted
        }
        worker.start()
        worker.join(TimeUnit.SECONDS.toMillis(30))
        assertFalse(worker.isAlive)
        assertTrue("A pooled scan worker must not keep a cancellation interrupt", flagClearedOnExit)
        return result
    }

    private fun scan(task: GetMediaAsynctask) = GetMediaAsynctask::class.java
        .getDeclaredMethod("doInBackground", Array<Void>::class.java).apply { isAccessible = true }
        .invoke(task, emptyArray<Void>()) as ArrayList<*>

    private fun favoritesScan(): GetMediaAsynctask = GetMediaAsynctask(
        context = context,
        mPath = FAVORITES,
        isPickImage = false,
        isPickVideo = false,
        showAll = false,
        cachedMediaFallback = ArrayList(),
        requestId = 1L,
        retainSortMetadata = true,
    ) { }

    @Test fun unrepresentableFavoriteDoesNotEraseTheAlbum() {
        val files = (0 until 8).map { photo("keep-%02d.jpg".format(it)) }
        // A row the snapshot cannot describe (not an absolute path) must be skipped,
        // not turned into "this album has no favorites".
        seedFavorites(files.map { it.path } + "favorites/escaped.jpg")

        val (count, state) = runScan()

        assertEquals(8, count)
        assertEquals(GalleryScanState.COMPLETE, state)
    }

    @Test fun scanWorkerLeavesNoPendingCancellationInterrupt() {
        seedFavorites((0 until 4).map { photo("cancel-%02d.jpg".format(it)).path })
        runScan(interruptWorker = true)
        // runScan asserts the flag is clear when the worker terminates.
    }

    /** Meanwhile the grid still needs a first screen before the scan can finish. */
    private fun cachedPreview(allowed: Set<String>): ArrayList<ThumbnailItem> {
        val latch = CountDownLatch(1)
        var preview = arrayListOf<ThumbnailItem>()
        context.getCachedMedia(FAVORITES, allowedFavoritePaths = allowed) { cached ->
            preview = cached
            latch.countDown()
        }
        assertTrue("cached favorites must be delivered", latch.await(20, TimeUnit.SECONDS))
        return preview
    }

    @Test fun cachedFavoriteRowsAreReadFromTheAllowedPathsNotOnlyTheJoin() {
        val files = (0 until 3).map { photo("cached-%02d.jpg".format(it)) }
        // Only the first file still has a favorites row; the session snapshot captured all
        // three. The relationship INNER JOIN alone previews one of them, so the album shows
        // nothing for the other two until the scan finishes.
        seedFavorites(listOf(files.first().path))
        dbExecutor.submit {
            context.mediaDB.insertAll(files.map { file ->
                Medium(null, file.name, file.path, root.path, 1000L, 1000L, 2L, TYPE_IMAGES, 0, false, 0L, 0L)
            })
        }.get(5, TimeUnit.SECONDS)

        assertEquals(3, cachedPreview(files.map { it.path }.toSet()).count { it is Medium })
        // An allowed list that names no cached row still yields nothing, not a crash.
        assertEquals(0, cachedPreview(emptySet()).count { it is Medium })
    }

}
