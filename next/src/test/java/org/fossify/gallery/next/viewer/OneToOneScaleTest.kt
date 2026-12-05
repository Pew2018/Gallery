package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class OneToOneScaleTest {
    @Test
    fun wideImageLargerThanView() {
        // Fit width = 1000; natural 4000 → 1:1 scale 4
        val scale = computeOneToOneScale(
            imageWidthPx = 4000,
            imageHeightPx = 2000,
            viewWidthPx = 1000f,
            viewHeightPx = 1000f,
        )
        assertEquals(4f, scale, 0.001f)
    }

    @Test
    fun tallImageUsesFittedWidthFromHeight() {
        // view 1000x1000, image 500x2000 → fit height, fittedW = 250 → scale = 500/250 = 2
        val scale = computeOneToOneScale(500, 2000, 1000f, 1000f)
        assertEquals(2f, scale, 0.001f)
    }

    @Test
    fun invalidSizesReturnOne() {
        assertEquals(1f, computeOneToOneScale(0, 100, 100f, 100f), 0f)
        assertEquals(1f, computeOneToOneScale(100, 100, 0f, 100f), 0f)
    }
}
