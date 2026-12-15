package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class EditorEnterTest {

    @Test
    fun zoomedRectIsTheFitWhenThereIsNoGesture() {
        val fit = ViewerRect(10f, 30f, 110f, 230f)
        assertRect(fit, zoomedPhotoRect(fit, scale = 1f, panX = 0f, panY = 0f))
    }

    @Test
    fun zoomScalesAboutTheCenterAndPanMovesThatCenter() {
        val fit = ViewerRect(0f, 0f, 100f, 200f)
        val zoomed = zoomedPhotoRect(fit, scale = 2f, panX = 10f, panY = -4f)
        assertEquals(200f, zoomed.width, 0.01f)
        assertEquals(400f, zoomed.height, 0.01f)
        assertEquals(60f, zoomed.centerX, 0.01f)
        assertEquals(96f, zoomed.centerY, 0.01f)
    }

    @Test
    fun editorPhotoKeepsAspectInsideTheStage() {
        val stage = ViewerRect(20f, 80f, 420f, 880f)
        val photo = editorPhotoRect(stage, imageAspect = 2f)
        assertEquals(2f, photo.aspect, 0.01f)
        assertEquals(stage.centerX, photo.centerX, 0.01f)
        assertEquals(400f, photo.width, 0.01f)
        assertEquals(200f, photo.height, 0.01f)
        assertEquals(true, photo.top > stage.top)
        assertEquals(true, photo.bottom < stage.bottom)
    }

    @Test
    fun freeLerpOvershootsInsteadOfClamping() {
        val start = ViewerRect(0f, 0f, 100f, 50f)
        val end = ViewerRect(10f, 20f, 110f, 70f)
        val past = lerpRectFree(start, end, 1.1f)
        assertEquals(11f, past.left, 0.01f)
        assertEquals(22f, past.top, 0.01f)
        assertEquals(111f, past.right, 0.01f)
        assertEquals(2f, past.aspect, 0.01f)
        assertRect(start, lerpRectFree(start, end, 0f))
        assertRect(end, lerpRectFree(start, end, 1f))
    }

    private fun assertRect(expected: ViewerRect, actual: ViewerRect) {
        assertEquals(expected.left, actual.left, 0.01f)
        assertEquals(expected.top, actual.top, 0.01f)
        assertEquals(expected.right, actual.right, 0.01f)
        assertEquals(expected.bottom, actual.bottom, 0.01f)
    }
}
