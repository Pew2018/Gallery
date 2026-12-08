package org.fossify.gallery.next.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorBitmapOpsTest {

    @Test
    fun videoTargetsAreRejectedAndStillImagesAreNot() {
        assertTrue(isVideoEditTarget("video/mp4", "/storage/a.jpg"))
        assertTrue(isVideoEditTarget("video/mp4; codecs=avc1", "/storage/a.jpg"))
        assertTrue(isVideoEditTarget(null, "/storage/emulated/0/DCIM/clip.MP4"))
        assertTrue(isVideoEditTarget("image/jpeg", "/storage/a.mkv"))
        assertFalse(isVideoEditTarget("image/jpeg", "/storage/a.jpg"))
        assertFalse(isVideoEditTarget("image/*", "/storage/a.png"))
        assertFalse(isVideoEditTarget(null, "/storage/a.jpeg"))
    }

    @Test
    fun saveNamesAndOverwriteFormats() {
        assertEquals("photo_edited.jpg", editedCopyName("photo.jpg"))
        assertEquals("photo_edited.jpg", saveAsFileName("/storage/DCIM/photo.jpg"))
        assertEquals("photo_edited.png", saveAsFileName("photo.png"))
        assertEquals("photo_edited.jpg", saveAsFileName("photo.heic"))
        assertEquals("photo_edited.jpg", pickerJpegName("photo.png"))
        assertEquals("photo_edited.jpg", pickerJpegName("photo.jpg"))
        assertTrue(overwriteFormatSupported("JPG"))
        assertTrue(overwriteFormatSupported(".png"))
        assertTrue(overwriteFormatSupported("webp"))
        assertFalse(overwriteFormatSupported("heic"))
        assertFalse(overwriteFormatSupported("gif"))
    }

    @Test
    fun geometryHelpers() {
        assertEquals(50 to 100, sizeAfterRotation(100, 50, 90))
        assertEquals(100 to 50, sizeAfterRotation(100, 50, 180))
        assertEquals(50 to 100, sizeAfterRotation(100, 50, -270))
        assertEquals(100 to 50, fittedSize(100, 50, 200, 200))
        assertEquals(100 to 50, fittedSize(200, 100, 100, 80))
        assertEquals(8, sampleSizeFor(10000, 8000, EDITOR_MAX_EDGE))
        assertEquals(1, sampleSizeFor(800, 600, EDITOR_MAX_EDGE))
        assertNull(boundedSize(0, 10))
        assertNull(boundedSize(EDITOR_MAX_OUTPUT_EDGE + 1, 10))
        assertEquals(20 to 10, boundedSize(20, 10))

        val square = centeredCropForAspect(100, 50, 1f, 1f)
        val pixels = cropPixelRect(100, 50, square)
        assertEquals(25, pixels.left)
        assertEquals(50, pixels.width)
        assertEquals(50, pixels.height)
        assertEquals(0, pixels.top)

        val clamped = clampCrop(NormalizedCrop(0.9f, 0.9f, 0.95f, 0.91f))
        assertTrue(clamped.right - clamped.left > 0.019f)
        assertTrue(clamped.bottom - clamped.top > 0.019f)
        assertEquals(0f to 0f, flippedNormalizedPoint(1f, 0f, horizontal = true))
        assertEquals(1f to 1f, flippedNormalizedPoint(1f, 0f, horizontal = false))
        assertEquals(8, mosaicBlockSize(2f))
        assertEquals(48, mosaicBlockSize(200f))
        assertTrue(brushDraftUsesColor(BrushMode.Color))
        assertFalse(brushDraftUsesColor(BrushMode.Mosaic))
        assertFalse(brushDraftUsesColor(BrushMode.Blur))
    }

    @Test
    fun viewMappingAndStrokeUndo() {
        val fitted = fitImage(200f, 200f, 100, 50)
        assertEquals(2f, fitted.scale, 0.001f)
        assertEquals(0f, fitted.offsetX, 0.001f)
        assertEquals(50f, fitted.offsetY, 0.001f)
        val point = viewToImage(100f, 100f, fitted, 100, 50)
        assertEquals(50f, point?.x ?: -1f, 0.001f)
        assertEquals(25f, point?.y ?: -1f, 0.001f)
        assertNull(viewToImage(0f, 0f, fitted, 100, 50))
        val back = imageToView(BrushPoint(50f, 25f), fitted)
        assertEquals(100f, back.first, 0.001f)
        assertEquals(100f, back.second, 0.001f)

        val strokes = listOf(
            BrushStroke(BrushMode.Color, 8f, 0xFFFF0000.toInt(), listOf(BrushPoint(1f, 1f))),
            BrushStroke(BrushMode.Mosaic, 16f, 0, listOf(BrushPoint(2f, 2f))),
        )
        assertEquals(1, dropLastStroke(strokes).size)
        assertEquals(BrushMode.Color, dropLastStroke(strokes).single().mode)
        assertTrue(dropLastStroke(emptyList()).isEmpty())
    }

    @Test
    fun filterMatricesStay4x5() {
        EditorFilter.entries.forEach { filter ->
            val matrix = colorMatrix(filter)
            assertEquals(20, matrix.size)
            assertEquals(1f, matrix[18], 0.001f)
        }
        val gray = colorMatrix(EditorFilter.Grayscale)
        assertEquals(gray[0], gray[5], 0.001f)
        assertEquals(gray[0], gray[10], 0.001f)
        val invert = colorMatrix(EditorFilter.Invert)
        assertEquals(255f, invert[4], 0.001f)
        val identity = colorMatrix(EditorFilter.None)
        assertEquals(1f, identity[0], 0f)
        assertEquals(0f, identity[1], 0f)
    }
}
