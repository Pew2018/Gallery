package org.fossify.gallery.next.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ConflictBatchTest {
    @Test
    fun applyAllKeepsOneBatch() {
        val paths = listOf("/a.jpg", "/b.jpg", "/c.jpg")
        assertEquals(paths to emptyList<String>(), conflictBatch(paths, listOf("/b.jpg", "/c.jpg"), true))
        assertEquals(paths to emptyList<String>(), conflictBatch(paths, emptyList(), false))
    }

    @Test
    fun withoutApplyAllOnlyTheFirstCollisionSharesTheRound() {
        val paths = listOf("/a.jpg", "/b.jpg", "/c.jpg")
        val (batch, rest) = conflictBatch(paths, listOf("/b.jpg", "/c.jpg"), false)
        assertEquals(listOf("/a.jpg", "/b.jpg"), batch)
        assertEquals(listOf("/c.jpg"), rest)
    }
}
