package org.fossify.gallery.next.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CropDragTest {

    @Test
    fun ratiosCoverTheChipSet() {
        assertNull(cropAspectRatio(CropAspect.Free))
        assertEquals(1f, cropAspectRatio(CropAspect.Square)!!, 0.001f)
        assertEquals(4f / 3f, cropAspectRatio(CropAspect.FourThree)!!, 0.001f)
        assertEquals(16f / 9f, cropAspectRatio(CropAspect.SixteenNine)!!, 0.001f)
    }

    @Test
    fun switchingRatioKeepsTheCentreAndCapsToTheImage() {
        val full = cropForAspect(NormalizedCrop.Full, 16f / 9f, 1000, 1000)
        val pixels = cropPixelRect(1000, 1000, full)
        assertEquals(1000, pixels.width)
        assertEquals(562, pixels.height)
        assertEquals(219, pixels.top)

        val centred = cropForAspect(NormalizedCrop(0.2f, 0.2f, 0.6f, 0.6f), 1f, 1000, 1000)
        val square = cropPixelRect(1000, 1000, centred)
        assertEquals(400, square.width)
        assertEquals(400, square.height)
        assertEquals(200, square.left)
        assertEquals(200, square.top)
    }

    @Test
    fun handleHitTestPrefersCornersThenEdges() {
        assertEquals(CropHandle.TopLeft, cropHandleAt(102f, 98f, 100f, 100f, 500f, 500f, 24f))
        assertEquals(CropHandle.BottomRight, cropHandleAt(498f, 502f, 100f, 100f, 500f, 500f, 24f))
        assertEquals(CropHandle.Left, cropHandleAt(98f, 300f, 100f, 100f, 500f, 500f, 24f))
        assertEquals(CropHandle.Top, cropHandleAt(300f, 98f, 100f, 100f, 500f, 500f, 24f))
        assertEquals(CropHandle.Move, cropHandleAt(300f, 300f, 100f, 100f, 500f, 500f, 24f))
        assertNull(cropHandleAt(50f, 50f, 100f, 100f, 500f, 500f, 24f))
    }

    @Test
    fun freeDragMovesAndClampsToTheImage() {
        val moved = dragCrop(
            crop = NormalizedCrop(0.2f, 0.2f, 0.8f, 0.8f),
            handle = CropHandle.Move,
            dxPx = 100f,
            dyPx = 50f,
            imageWidth = 1000,
            imageHeight = 1000,
            aspect = null,
            minSizePx = 100f,
        )
        assertEquals(0.3f, moved.left, 0.001f)
        assertEquals(0.9f, moved.right, 0.001f)
        assertEquals(0.25f, moved.top, 0.001f)
        assertEquals(0.85f, moved.bottom, 0.001f)

        val stuck = dragCrop(
            crop = NormalizedCrop.Full,
            handle = CropHandle.Move,
            dxPx = 100f,
            dyPx = 100f,
            imageWidth = 1000,
            imageHeight = 1000,
            aspect = null,
            minSizePx = 100f,
        )
        assertEquals(NormalizedCrop.Full, stuck)
    }

    @Test
    fun freeEdgesStopAtTheMinimumSize() {
        val left = dragCrop(
            crop = NormalizedCrop(0.2f, 0.2f, 0.8f, 0.8f),
            handle = CropHandle.Left,
            dxPx = 100f,
            dyPx = 0f,
            imageWidth = 1000,
            imageHeight = 1000,
            aspect = null,
            minSizePx = 100f,
        )
        assertEquals(0.3f, left.left, 0.001f)

        val pinned = dragCrop(
            crop = NormalizedCrop(0.2f, 0.2f, 0.8f, 0.8f),
            handle = CropHandle.Left,
            dxPx = 5000f,
            dyPx = 0f,
            imageWidth = 1000,
            imageHeight = 1000,
            aspect = null,
            minSizePx = 100f,
        )
        assertEquals(0.7f, pinned.left, 0.001f)
        assertEquals(0.8f, pinned.right, 0.001f)
    }

    @Test
    fun lockedCornerKeepsTheRatioAndTheOppositeCorner() {
        val next = dragCrop(
            crop = NormalizedCrop(0.2f, 0.2f, 0.8f, 0.8f),
            handle = CropHandle.BottomRight,
            dxPx = 200f,
            dyPx = 0f,
            imageWidth = 1000,
            imageHeight = 1000,
            aspect = 1f,
            minSizePx = 100f,
        )
        val pixels = cropPixelRect(1000, 1000, next)
        assertEquals(200, pixels.left)
        assertEquals(200, pixels.top)
        assertEquals(800, pixels.width)
        assertEquals(800, pixels.height)
    }

    @Test
    fun lockedEdgeScalesAroundTheCentre() {
        val next = dragCrop(
            crop = NormalizedCrop(0.25f, 0.25f, 0.75f, 0.75f),
            handle = CropHandle.Right,
            dxPx = 100f,
            dyPx = 0f,
            imageWidth = 1000,
            imageHeight = 1000,
            aspect = 1f,
            minSizePx = 100f,
        )
        val pixels = cropPixelRect(1000, 1000, next)
        assertEquals(200, pixels.left)
        assertEquals(200, pixels.top)
        assertEquals(600, pixels.width)
        assertEquals(600, pixels.height)
    }

    @Test
    fun lockedSixteenNineStaysWideWhenTheCornerMoves() {
        val next = dragCrop(
            crop = NormalizedCrop(0.25f, 0.25f, 0.75f, 0.75f),
            handle = CropHandle.Right,
            dxPx = 80f,
            dyPx = 0f,
            imageWidth = 1600,
            imageHeight = 900,
            aspect = 16f / 9f,
            minSizePx = 100f,
        )
        val pixels = cropPixelRect(1600, 900, next)
        assertEquals(16f / 9f, pixels.width.toFloat() / pixels.height.toFloat(), 0.01f)
        assertEquals(800f, pixels.left + pixels.width / 2f, 0.5f)
        assertEquals(450f, pixels.top + pixels.height / 2f, 0.5f)
    }
}
