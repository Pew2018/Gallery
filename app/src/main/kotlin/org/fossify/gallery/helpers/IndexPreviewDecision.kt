package org.fossify.gallery.helpers

/**
 * Decides whether a folder page may publish an unfinished index slice as its first frame.
 *
 * The index cursor is consumed in provider order, so the slice is "the first N rows the
 * provider happened to return", not "the first N rows this folder will show". Publishing it
 * and then the sorted viewport made the grid publish two different 24-item lists within
 * 100ms and visibly swap rows. With a cache preview already on screen there is no need for
 * that slice at all: only the sorted viewport is published.
 */
internal object IndexPreviewDecision {
    fun shouldPublishEarlySlice(hasCachePreviewRows: Boolean): Boolean = !hasCachePreviewRows
}
