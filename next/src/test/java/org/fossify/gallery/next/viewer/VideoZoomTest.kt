package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoZoomTest {

    @Test
    fun stageRectFitsTheClipInsideTheStageAndCentresIt() {
        val rect = videoStageRect(1920, 1080, stageWidthPx = 1000f, stageHeightPx = 1000f)
        assertEquals(1000f, rect.width, 0.01f)
        assertEquals(562.5f, rect.height, 0.01f)
        assertEquals(0f, rect.left, 0.01f)
        assertEquals((1000f - 562.5f) / 2f, rect.top, 0.01f)

        val portrait = videoStageRect(1080, 1920, stageWidthPx = 1000f, stageHeightPx = 500f)
        assertEquals(281.25f, portrait.width, 0.01f)
        assertEquals(500f, portrait.height, 0.01f)
        assertEquals((1000f - 281.25f) / 2f, portrait.left, 0.01f)
        assertEquals(0f, portrait.top, 0.01f)
    }

    @Test
    fun stageRectFallsBackUntilSizeIsKnown() {
        // Unknown clip size: the stage itself is the zoom box.
        assertEquals(
            ViewerRect(0f, 0f, 800f, 600f),
            videoStageRect(0, 0, stageWidthPx = 800f, stageHeightPx = 600f),
        )
        // Degenerate stage has no box at all.
        assertEquals(ViewerRect.Zero, videoStageRect(1920, 1080, stageWidthPx = 0f, stageHeightPx = 600f))
        assertEquals(ViewerRect.Zero, videoStageRect(1920, 1080, stageWidthPx = 800f, stageHeightPx = 0f))
    }

    @Test
    fun focalMappingMatchesGraphicsLayerTransform() {
        // Fitted box centred in its stage; scale about the box centre then translate.
        val box = ViewerRect(100f, 100f, 900f, 500f)
        val focal = videoPageFocal(
            pageX = 520f,
            pageY = 310f,
            box = box,
            zoom = 2f,
            panX = 20f,
            panY = -10f,
        )
        // x: box.width / 2 + (page.x - (centerX + panX)) / zoom
        assertEquals(400f, focal.x, 0.01f)
        assertEquals(210f, focal.y, 0.01f)

        // At rest with no pan the stage centre lands on the box centre.
        val centre = videoPageFocal(500f, 300f, box, zoom = 1f, panX = 0f, panY = 0f)
        assertEquals(box.width / 2f, centre.x, 0.01f)
        assertEquals(box.height / 2f, centre.y, 0.01f)
    }

    @Test
    fun settleRestoresFitOrClampsPanToTheStage() {
        // At or below the settle threshold the clip returns to fit.
        assertEquals(1f, settleVideoZoom(1f, ViewerOffset(40f, -20f), 1000, 500, 1000f, 1000f).first, 0.0001f)
        assertEquals(
            ViewerOffset.Zero,
            settleVideoZoom(ZOOM_SETTLE_SCALE, ViewerOffset(40f, -20f), 1000, 500, 1000f, 1000f).second,
        )

        // Letterboxed clip: 2x zoom leaves 500px horizontal pan room and none vertically.
        val (scale, offset) = settleVideoZoom(
            scale = 2f,
            offset = ViewerOffset(900f, 50f),
            videoWidthPx = 1000,
            videoHeightPx = 500,
            stageWidthPx = 1000f,
            stageHeightPx = 1000f,
        )
        assertEquals(2f, scale, 0.0001f)
        assertEquals(500f, offset.x, 0.01f)
        assertEquals(0f, offset.y, 0.01f)

        // A zoomed pose inside bounds is kept as-is.
        val kept = settleVideoZoom(1.5f, ViewerOffset(100f, 0f), 1000, 500, 1000f, 1000f)
        assertEquals(1.5f, kept.first, 0.0001f)
        assertTrue(kept.second.x == 100f)
    }
}
