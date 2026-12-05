package org.fossify.gallery.next.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortraitRulesTest {

    @Test
    fun directoryNameMustStartWithImg() {
        assertTrue(isPortraitDirectoryName("img_burst"))
        assertTrue(isPortraitDirectoryName("IMG_001"))
        assertFalse(isPortraitDirectoryName("camera"))
    }

    @Test
    fun prefersCoverChild() {
        assertEquals(
            "Cover.jpg",
            portraitCoverChildName(listOf("a.jpg", "Cover.jpg", "b.jpg")),
        )
    }

    @Test
    fun fallsBackToFirstChild() {
        assertEquals("a.jpg", portraitCoverChildName(listOf("a.jpg", "b.jpg")))
    }

    @Test
    fun emptyChildrenYieldNull() {
        assertNull(portraitCoverChildName(emptyList()))
    }

    @Test
    fun coverFileDetection() {
        assertTrue(isPortraitCoverFile("img_burst", "cover.jpg"))
        assertFalse(isPortraitCoverFile("camera", "cover.jpg"))
        assertFalse(isPortraitCoverFile("img_burst", "frame.jpg"))
    }
}
