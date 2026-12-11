package org.fossify.gallery.next.browse

import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionModelTest {

    private val order = listOf("a", "b", "c", "d", "e")

    @Test
    fun toggleAddsThenRemovesAndMovesAnchor() {
        val first = SelectionState(SelectionScope.Media).toggle("b")
        assertEquals(setOf("b"), first.ids)
        assertEquals("b", first.anchor)

        val second = first.toggle("d")
        assertEquals(setOf("b", "d"), second.ids)
        assertEquals("d", second.anchor)

        val third = second.toggle("b")
        assertEquals(setOf("d"), third.ids)
        // Removing keeps the anchor on the removed item so a later drag extends from it.
        assertEquals("b", third.anchor)
    }

    @Test
    fun runBetweenIsInclusiveAndNormalisesDirection() {
        assertEquals(listOf("b", "c", "d"), runBetween(order, "b", "d"))
        assertEquals(listOf("b", "c", "d"), runBetween(order, "d", "b"))
        assertEquals(listOf("c"), runBetween(order, "c", "c"))
    }

    @Test
    fun runBetweenIgnoresMissingEndpoints() {
        // The list can be re-sorted or filtered between two touches.
        assertEquals(emptyList<String>(), runBetween(order, "b", "zz"))
        assertEquals(emptyList<String>(), runBetween(listOf<String>(), "a", "b"))
    }

    @Test
    fun paintRunAddsOnlyTheRun() {
        val start = setOf("a")
        val painted = paintRun(start, order, anchorId = "c", targetId = "e", select = true)
        assertEquals(setOf("a", "c", "d", "e"), painted)
    }

    @Test
    fun paintRunRecomputesFromGestureStartSoDraggingBackDeselects() {
        val gestureStart = emptySet<String>()
        val forward = paintRun(gestureStart, order, "b", "e", select = true)
        assertEquals(setOf("b", "c", "d", "e"), forward)
        // Finger returns to "c": the run shrinks back to b..c.
        val back = paintRun(gestureStart, order, "b", "c", select = true)
        assertEquals(setOf("b", "c"), back)
    }

    @Test
    fun paintRunRemovesRunsAndLeavesOtherItemsAlone() {
        val gestureStart = setOf("a", "b", "c")
        val removed = paintRun(gestureStart, order, "b", "c", select = false)
        assertEquals(setOf("a"), removed)
    }

    @Test
    fun paintRunReversedRemoval() {
        val gestureStart = setOf("c", "d", "e")
        val removed = paintRun(gestureStart, order, "d", "c", select = false)
        assertEquals(setOf("e"), removed)
    }

    @Test
    fun pruneDropsVanishedIds() {
        val ids = setOf("a", "b", "z")
        assertEquals(setOf("a", "b"), pruneSelection(ids, setOf("a", "b", "c")))
        // Untouched when everything still exists (identity is kept for cheap comparisons).
        assertEquals(ids, pruneSelection(ids, setOf("a", "b", "z")))
    }

    @Test
    fun withoutClearsDanglingAnchor() {
        val state = SelectionState(SelectionScope.Media, ids = setOf("a", "b"), anchor = "a")
        assertNull(state.without("a").anchor)
        assertEquals("a", state.without("b").anchor)
    }

    @Test
    fun selectingTracksEmptiness() {
        assertFalse(SelectionState(SelectionScope.Folder).selecting)
        assertTrue(SelectionState(SelectionScope.Folder, ids = setOf("/x")).selecting)
    }

    @Test
    fun selectAllTakesTheVisibleOrder() {
        assertEquals(setOf("a", "b"), selectAll(listOf("a", "b", "a")))
    }
}

class SelectionSummaryTest {

    private fun item(id: String, kind: MediaKind, size: Long) = MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = id.substringBeforeLast('/'),
        mime = "image/jpeg",
        kind = kind,
        sizeBytes = size,
        modifiedAt = 0L,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )

    @Test
    fun countsKindsAndBytes() {
        val media = mapOf(
            "/p/1.jpg" to item("/p/1.jpg", MediaKind.Image, 100),
            "/p/2.mp4" to item("/p/2.mp4", MediaKind.Video, 200),
        )
        val folders = mapOf("/p/sub" to SelectionFolder("/p/sub", 50))
        val summary = summarizeSelection(setOf("/p/1.jpg", "/p/2.mp4", "/p/sub"), media, folders)
        assertEquals(1, summary.images)
        assertEquals(1, summary.videos)
        assertEquals(1, summary.folders)
        assertEquals(350L, summary.totalBytes)
        assertEquals(3, summary.total)
    }

    @Test
    fun unknownIdsAreIgnored() {
        val summary = summarizeSelection(setOf("/gone.jpg"), emptyMap(), emptyMap())
        assertTrue(summary.empty)
        assertEquals(0L, summary.totalBytes)
    }

    @Test
    fun emptySelectionIsEmptySummary() {
        assertTrue(summarizeSelection(emptySet(), emptyMap(), emptyMap()).empty)
    }

    @Test
    fun favoriteIsOnlyTrueWhenEveryIdIsFavorite() {
        assertTrue(allSelectedFavorite(setOf("a", "b"), setOf("a", "b", "c")))
        assertFalse(allSelectedFavorite(setOf("a", "b"), setOf("a")))
        assertFalse(allSelectedFavorite(emptySet(), setOf("a")))
    }
}
