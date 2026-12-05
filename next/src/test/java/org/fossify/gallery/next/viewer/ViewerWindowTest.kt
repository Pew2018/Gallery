package org.fossify.gallery.next.viewer

import android.content.pm.ActivityInfo
import org.fossify.gallery.next.userdata.ViewerOrientationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ViewerWindowTest {
    @Test
    fun aspectRatioDiffersFromFollowSystem() {
        val follow = orientationFlag(ViewerOrientationMode.FollowSystem)
        val landscape = orientationFlag(ViewerOrientationMode.AspectRatio, 1920, 1080)
        val portrait = orientationFlag(ViewerOrientationMode.AspectRatio, 1080, 1920)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, follow)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, landscape)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, portrait)
        assertNotEquals(follow, landscape)
        assertNotEquals(follow, portrait)
    }

    @Test
    fun cutoutSnapshotStoresMode() {
        val snap = CutoutLayoutSnapshot(mode = 1)
        assertEquals(1, snap.mode)
    }
}
