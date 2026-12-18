package org.fossify.gallery.next.viewer

import org.fossify.gallery.next.ui.viewerActionPage
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerActionPageTest {
    @Test
    fun flingUsesTheTargetPage() {
        assertEquals(4, viewerActionPage(scrollInProgress = true, targetPage = 4, currentPage = 2))
        assertEquals(2, viewerActionPage(scrollInProgress = false, targetPage = 4, currentPage = 2))
    }
}
