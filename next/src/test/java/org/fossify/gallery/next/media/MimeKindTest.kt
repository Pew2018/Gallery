package org.fossify.gallery.next.media

import org.fossify.gallery.next.index.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Test

class MimeKindTest {

    @Test
    fun gifFromMime() {
        assertEquals(MediaKind.Gif, kindFromMime("image/gif"))
    }

    @Test
    fun svgFromMime() {
        assertEquals(MediaKind.Svg, kindFromMime("image/svg+xml"))
    }

    @Test
    fun rawFromExtension() {
        assertEquals(MediaKind.Raw, kindFromMime("", "dng"))
        assertEquals(MediaKind.Raw, kindFromMime("image/x-adobe-dng", "dng"))
    }

    @Test
    fun videoFromMime() {
        assertEquals(MediaKind.Video, kindFromMime("video/mp4", "mp4"))
    }

    @Test
    fun imageDefault() {
        assertEquals(MediaKind.Image, kindFromMime("image/jpeg", "jpg"))
    }
}
