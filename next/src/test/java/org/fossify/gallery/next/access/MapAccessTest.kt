package org.fossify.gallery.next.access

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapAccessTest {

    @Test
    fun api34WithNoGrantsIsNone() {
        val snapshot = mapAccess(grants(sdk = 34))
        assertEquals(AccessLevel.None, snapshot.level)
        assertFalse(snapshot.canReadMediaLocation)
        assertFalse(snapshot.level.canReadOrdinaryMedia)
    }

    @Test
    fun api34SelectedPhotosArePartial() {
        val snapshot = mapAccess(grants(sdk = 34, selected = true))
        assertEquals(AccessLevel.Partial, snapshot.level)
        assertFalse(snapshot.level.canReadOrdinaryMedia)
    }

    @Test
    fun api34ImagesOnlyArePartial() {
        assertEquals(AccessLevel.Partial, mapAccess(grants(sdk = 34, images = true)).level)
    }

    @Test
    fun api34VideoOnlyIsPartial() {
        assertEquals(AccessLevel.Partial, mapAccess(grants(sdk = 34, video = true)).level)
    }

    @Test
    fun api34ImagesAndVideoAreMedia() {
        val snapshot = mapAccess(grants(sdk = 34, images = true, video = true))
        assertEquals(AccessLevel.Media, snapshot.level)
        assertTrue(snapshot.level.canReadOrdinaryMedia)
        assertFalse(snapshot.canReadMediaLocation)
    }

    @Test
    fun api34FullMediaBeatsSelectedPhotos() {
        val snapshot = mapAccess(
            grants(sdk = 34, images = true, video = true, selected = true),
        )
        assertEquals(AccessLevel.Media, snapshot.level)
    }

    @Test
    fun api34ManageExternalStorageIsAllFilesWithoutMediaGrants() {
        val snapshot = mapAccess(grants(sdk = 34, manage = true))
        assertEquals(AccessLevel.AllFiles, snapshot.level)
        assertTrue(snapshot.level.canReadOrdinaryMedia)
    }

    @Test
    fun locationDoesNotChangeLevel() {
        val withLocation = mapAccess(grants(sdk = 34, manage = true, location = true))
        val withoutLocation = mapAccess(grants(sdk = 34, manage = true, location = false))
        assertEquals(AccessLevel.AllFiles, withLocation.level)
        assertEquals(withoutLocation.level, withLocation.level)
        assertTrue(withLocation.canReadMediaLocation)
        assertFalse(withoutLocation.canReadMediaLocation)
    }

    @Test
    fun api33SelectedFlagAloneIsNone() {
        assertEquals(AccessLevel.None, mapAccess(grants(sdk = 33, selected = true)).level)
    }

    @Test
    fun api33ImagesOnlyArePartial() {
        assertEquals(AccessLevel.Partial, mapAccess(grants(sdk = 33, images = true)).level)
    }

    @Test
    fun api33ImagesAndVideoAreMedia() {
        assertEquals(
            AccessLevel.Media,
            mapAccess(grants(sdk = 33, images = true, video = true)).level,
        )
    }

    @Test
    fun api32ReadStorageIsMedia() {
        assertEquals(AccessLevel.Media, mapAccess(grants(sdk = 32, readStorage = true)).level)
    }

    @Test
    fun api32WithNoGrantsIsNone() {
        assertEquals(AccessLevel.None, mapAccess(grants(sdk = 32)).level)
    }

    @Test
    fun api32ManageExternalStorageIsAllFiles() {
        val snapshot = mapAccess(grants(sdk = 32, manage = true))
        assertEquals(AccessLevel.AllFiles, snapshot.level)
        assertTrue(snapshot.level.canReadOrdinaryMedia)
    }

    @Test
    fun api32ManageBeatsReadStorage() {
        assertEquals(
            AccessLevel.AllFiles,
            mapAccess(grants(sdk = 32, readStorage = true, manage = true)).level,
        )
    }

    @Test
    fun api29ReadStorageIsMedia() {
        assertEquals(AccessLevel.Media, mapAccess(grants(sdk = 29, readStorage = true)).level)
    }

    @Test
    fun api29ManageFlagAloneIsNone() {
        assertEquals(AccessLevel.None, mapAccess(grants(sdk = 29, manage = true)).level)
    }

    @Test
    fun api29ManageFlagDoesNotUpgradeReadStorage() {
        assertEquals(
            AccessLevel.Media,
            mapAccess(grants(sdk = 29, readStorage = true, manage = true)).level,
        )
    }

    @Test
    fun api28ReadStorageIsAllFiles() {
        val snapshot = mapAccess(grants(sdk = 28, readStorage = true))
        assertEquals(AccessLevel.AllFiles, snapshot.level)
        assertTrue(snapshot.level.canReadOrdinaryMedia)
    }

    @Test
    fun api28WithoutReadIsNone() {
        assertEquals(AccessLevel.None, mapAccess(grants(sdk = 28, manage = true)).level)
    }

    @Test
    fun api26ReadStorageIsAllFiles() {
        val snapshot = mapAccess(grants(sdk = 26, readStorage = true, location = true))
        assertEquals(AccessLevel.AllFiles, snapshot.level)
        assertTrue(snapshot.level.canReadOrdinaryMedia)
        assertTrue(snapshot.canReadMediaLocation)
    }

    @Test
    fun onlyMediaAndAllFilesSeeOrdinaryMedia() {
        assertFalse(AccessLevel.None.canReadOrdinaryMedia)
        assertFalse(AccessLevel.Partial.canReadOrdinaryMedia)
        assertTrue(AccessLevel.Media.canReadOrdinaryMedia)
        assertTrue(AccessLevel.AllFiles.canReadOrdinaryMedia)
    }

    private fun grants(
        sdk: Int,
        images: Boolean = false,
        video: Boolean = false,
        selected: Boolean = false,
        readStorage: Boolean = false,
        manage: Boolean = false,
        location: Boolean = false,
    ): AccessGrants {
        return AccessGrants(
            sdkInt = sdk,
            readMediaImages = images,
            readMediaVideo = video,
            readMediaVisualUserSelected = selected,
            readExternalStorage = readStorage,
            manageExternalStorage = manage,
            accessMediaLocation = location,
        )
    }
}
