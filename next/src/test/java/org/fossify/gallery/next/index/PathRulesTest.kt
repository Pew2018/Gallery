package org.fossify.gallery.next.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PathRulesTest {

    @Test
    fun foldsDotAndDotDot() {
        assertEquals("/a/c", normalizeAbsolutePath("/a/./b/../c"))
    }

    @Test
    fun collapsesRepeatedSlashes() {
        assertEquals("/a/b/c", normalizeAbsolutePath("/a//b///c"))
    }

    @Test
    fun stripsTrailingSlashExceptRoot() {
        assertEquals("/a/b", normalizeAbsolutePath("/a/b/"))
        assertEquals("/", normalizeAbsolutePath("/"))
        assertEquals("/", normalizeAbsolutePath("///"))
    }

    @Test
    fun parentFolderPathStopsAtRoot() {
        assertEquals("/sdcard/DCIM", parentFolderPath("/sdcard/DCIM/x.jpg"))
        assertEquals("/", parentFolderPath("/file.jpg"))
        assertEquals("/", parentFolderPath("/"))
    }

    @Test
    fun nomediaFalseWhenMarkersMiss() {
        assertFalse(
            isUnderNomedia(
                "/sdcard/DCIM/x.jpg",
                setOf("/sdcard/secret"),
            ),
        )
    }

    @Test
    fun nomediaTrueForDirectChild() {
        assertTrue(
            isUnderNomedia(
                "/sdcard/secret/x.jpg",
                setOf("/sdcard/secret"),
            ),
        )
    }

    @Test
    fun nomediaTrueForNestedChild() {
        assertTrue(
            isUnderNomedia(
                "/sdcard/secret/sub/x.jpg",
                setOf("/sdcard/secret"),
            ),
        )
    }

    @Test
    fun nomediaTrueWhenFileParentIsMarker() {
        assertTrue(
            isUnderNomedia(
                "/sdcard/secret/photo.jpg",
                setOf("/sdcard/secret"),
            ),
        )
    }

    @Test
    fun nomediaMarkersAreNormalized() {
        assertTrue(
            isUnderNomedia(
                "/sdcard/secret/x.jpg",
                setOf("/sdcard/./secret/"),
            ),
        )
    }
}
