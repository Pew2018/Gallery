package org.fossify.gallery.next.system

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.browse.EXTERNAL_VIEW_KEY
import org.fossify.gallery.next.browse.isSyntheticContentKey
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemIntentTest {

    @Test
    fun classifiesGalleryEntryPoints() {
        assertEquals(SystemIntentKind.View, classifySystemIntent(ACTION_VIEW))
        assertEquals(SystemIntentKind.CameraReview, classifySystemIntent(ACTION_CAMERA_REVIEW))
        assertEquals(SystemIntentKind.CameraReview, classifySystemIntent(ACTION_PROVIDER_REVIEW))
        assertEquals(SystemIntentKind.CameraReview, classifySystemIntent(ACTION_REVIEW_SECURE))
        assertEquals(SystemIntentKind.Pick, classifySystemIntent(ACTION_PICK))
        assertEquals(SystemIntentKind.GetContent, classifySystemIntent(ACTION_GET_CONTENT))
        assertEquals(SystemIntentKind.SetWallpaper, classifySystemIntent(ACTION_SET_WALLPAPER))
        assertEquals(SystemIntentKind.SetWallpaper, classifySystemIntent(ACTION_ATTACH_DATA))
        assertEquals(SystemIntentKind.Edit, classifySystemIntent(ACTION_EDIT))
        assertEquals(SystemIntentKind.Crop, classifySystemIntent(ACTION_CROP))
        assertEquals(SystemIntentKind.AppSettings, classifySystemIntent(ACTION_APPLICATION_PREFERENCES))
        assertEquals(SystemIntentKind.WidgetConfigure, classifySystemIntent(ACTION_APPWIDGET_CONFIGURE))
        assertEquals(SystemIntentKind.OpenFolder, classifySystemIntent(ACTION_OPEN_FOLDER))
        assertEquals(SystemIntentKind.OpenCamera, classifySystemIntent(ACTION_OPEN_CAMERA))
        assertEquals(SystemIntentKind.None, classifySystemIntent("android.intent.action.MAIN"))
        assertEquals(SystemIntentKind.None, classifySystemIntent(null))
    }

    @Test
    fun editAndCropOpenTheEditorAndViewOpensOneFile() {
        assertTrue(opensImageEditor(SystemIntentKind.Edit))
        assertTrue(opensImageEditor(SystemIntentKind.Crop))
        assertFalse(opensImageEditor(SystemIntentKind.View))
        assertFalse(opensImageEditor(SystemIntentKind.Pick))
        assertTrue(opensSingleFile(SystemIntentKind.View))
        assertTrue(opensSingleFile(SystemIntentKind.CameraReview))
        assertFalse(opensSingleFile(SystemIntentKind.Pick))
        assertFalse(opensSingleFile(SystemIntentKind.GetContent))
        assertTrue(isPicker(SystemIntentKind.Pick))
        assertTrue(isPicker(SystemIntentKind.GetContent))
    }

    @Test
    fun viewTargetIsOnlyTheResolvedFile() {
        val target = externalViewerTarget("/storage/emulated/0/DCIM/../Pictures/a.jpg")
        assertEquals(EXTERNAL_VIEW_KEY, target.folderKey)
        assertEquals(listOf("/storage/emulated/0/Pictures/a.jpg"), target.ids)
        val library = listOf(
            "/storage/emulated/0/Pictures/a.jpg",
            "/storage/emulated/0/Pictures/b.jpg",
            "/storage/emulated/0/DCIM/c.jpg",
        )
        assertEquals(1, target.ids.size)
        assertFalse(target.ids.containsAll(library))
        assertTrue(isSyntheticContentKey(target.folderKey))
        assertFalse(isSyntheticContentKey("/storage/emulated/0/Pictures"))
    }

    @Test
    fun externalItemReusesSnapshotRecord() {
        val stored = item("/storage/emulated/0/Pictures/a.jpg", size = 42)
        val other = item("/storage/emulated/0/Pictures/b.jpg", size = 7)
        val resolved = mediaItemForExternalPath(
            "/storage/emulated/0/Pictures/a.jpg",
            "image/png",
            listOf(other, stored),
        )
        assertEquals(stored, resolved)
        assertEquals(42L, resolved.sizeBytes)

        val synthetic = mediaItemForExternalPath(
            "/storage/emulated/0/Pictures/missing.jpg",
            "image/png",
            listOf(stored),
        )
        assertEquals("/storage/emulated/0/Pictures/missing.jpg", synthetic.id)
        assertEquals("image/png", synthetic.mime)
        assertEquals(MediaKind.Image, synthetic.kind)
        assertEquals("/storage/emulated/0/Pictures", synthetic.folderPath)
    }

    @Test
    fun resolvesFileFileProviderAndDocumentUris() {
        val authority = "org.fossify.gallery.next.debug.fileprovider"
        assertEquals(
            "/storage/emulated/0/DCIM/a b.jpg",
            pathFromUriString("file:///storage/emulated/0/DCIM/a%20b.jpg", authority),
        )
        assertEquals(
            "/storage/emulated/0/DCIM/日.jpg",
            pathFromUriString(
                "file:///storage/emulated/0/DCIM/%E6%97%A5.jpg",
                authority,
            ),
        )
        assertEquals(
            "/storage/emulated/0/DCIM/a.jpg",
            pathFromUriString("file://localhost/storage/emulated/0/DCIM/a.jpg", authority),
        )
        assertEquals(
            "/storage/emulated/0/DCIM/a.jpg",
            pathFromUriString(
                "content://$authority/root/storage/emulated/0/DCIM/a.jpg",
                authority,
            ),
        )
        assertEquals(
            "/storage/emulated/0/Download/a.jpg",
            pathFromUriString(
                "content://com.android.externalstorage.documents/document/primary%3ADownload%2Fa.jpg",
                authority,
            ),
        )
        assertEquals(
            "/storage/ABCD-1234/DCIM/a.jpg",
            pathFromDocumentId("ABCD-1234:DCIM/a.jpg"),
        )
        assertEquals(
            "/storage/emulated/0/a.jpg",
            pathFromDocumentId("raw:/storage/emulated/0/a.jpg"),
        )
        assertNull(
            pathFromUriString("content://media/external/images/media/10", authority),
        )
        assertNull(
            pathFromUriString(
                "content://org.fossify.gallery.next.fileprovider/root/storage/emulated/0/a.jpg",
                authority,
            ),
        )
        assertNull(pathFromUriString("DCIM/a.jpg", authority))
        assertNull(pathFromUriString("", authority))
    }

    @Test
    fun pickFilterFollowsMimeAndDoesNotKeepTheOtherKind() {
        val image = item("/storage/emulated/0/a.jpg", mime = "image/jpeg", kind = MediaKind.Image)
        val png = item("/storage/emulated/0/b.png", mime = "image/png", kind = MediaKind.Image)
        val video = item("/storage/emulated/0/c.mp4", mime = "video/mp4", kind = MediaKind.Video)
        assertTrue(pickAccepts(image, "image/*"))
        assertFalse(pickAccepts(video, "image/*"))
        assertTrue(pickAccepts(video, "video/*"))
        assertFalse(pickAccepts(image, "video/*"))
        assertTrue(pickAccepts(image, "image/jpeg"))
        assertFalse(pickAccepts(png, "image/jpeg"))
        assertTrue(pickAccepts(video, null))
        val snapshot = IndexSnapshot(
            generation = 1,
            folders = emptyList(),
            items = listOf(image, png, video),
            accessLevel = AccessLevel.Media,
            complete = true,
            scannedAt = 1,
        )
        assertEquals(
            listOf(image.id, png.id),
            snapshotForSelection(snapshot, "image/*").items.map { it.id },
        )
    }

    @Test
    fun widgetBindingCoverAndEmptyState() {
        val stored = widgetBindingEntries(3, "/storage/emulated/0/DCIM/Camera", true)
        val binding = readWidgetBinding(stored, 3)
        assertEquals("/storage/emulated/0/DCIM/Camera", binding?.folderPath)
        assertEquals(true, binding?.showName)
        assertEquals(
            false,
            readWidgetBinding(stored + (widgetShowNameKey(3) to "false"), 3)?.showName,
        )
        assertNull(readWidgetBinding(emptyMap(), 3))
        assertEquals(listOf(3), widgetIdsIn(stored))

        val missing = renderFolderWidget(
            "/storage/emulated/0/DCIM",
            showName = true,
            directoryExists = false,
            coverPath = "/storage/emulated/0/DCIM/a.jpg",
        )
        assertTrue(missing.missing)
        assertNull(missing.title)
        assertNull(missing.coverPath)

        val named = renderFolderWidget(
            "/storage/emulated/0/DCIM",
            showName = true,
            directoryExists = true,
            coverPath = "/storage/emulated/0/DCIM/a.jpg",
        )
        assertFalse(named.missing)
        assertEquals("DCIM", named.title)
        assertEquals("/storage/emulated/0/DCIM/a.jpg", named.coverPath)

        val nameless = renderFolderWidget(
            "/storage/emulated/0/DCIM",
            showName = false,
            directoryExists = true,
            coverPath = null,
        )
        assertNull(nameless.title)

        assertEquals(
            "/storage/emulated/0/DCIM/custom.jpg",
            widgetCoverPath(
                folderPath = "/storage/emulated/0/DCIM",
                coverOverride = "/storage/emulated/0/DCIM/custom.jpg",
                snapshotCover = "/storage/emulated/0/DCIM/auto.jpg",
                fileExists = { it.endsWith("custom.jpg") },
            ),
        )
        assertEquals(
            "/storage/emulated/0/DCIM/auto.jpg",
            widgetCoverPath(
                folderPath = "/storage/emulated/0/DCIM",
                coverOverride = "/storage/emulated/0/Other/custom.jpg",
                snapshotCover = "/storage/emulated/0/DCIM/auto.jpg",
                fileExists = { true },
            ),
        )
        assertEquals(8, bitmapSampleSize(4000, 3000, 512))
        assertEquals(1, bitmapSampleSize(400, 300, 512))
    }

    private fun item(
        id: String,
        mime: String = "image/jpeg",
        kind: MediaKind = MediaKind.Image,
        size: Long = 10,
    ) = MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = id.substringBeforeLast('/').ifEmpty { "/" },
        mime = mime,
        kind = kind,
        sizeBytes = size,
        modifiedAt = 1,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
