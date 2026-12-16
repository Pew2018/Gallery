package org.fossify.gallery.next.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalMediaNoticeTest {
    @Test
    fun parsesImageAndVideoItemUris() {
        val image = parseMediaStoreNotice("content://media/external/images/media/123")
        assertEquals(listOf(123L), image.imageIds)
        assertTrue(image.videoIds.isEmpty())
        assertFalse(image.imagesCollection)

        val video = parseMediaStoreNotice("content://media/external_primary/video/media/45")
        assertEquals(listOf(45L), video.videoIds)
        assertFalse(video.videosCollection)
    }

    @Test
    fun parsesCollectionUrisAndBlankNotices() {
        val images = parseMediaStoreNotice("content://media/external/images/media")
        assertTrue(images.imagesCollection)
        assertFalse(images.videosCollection)

        val videos = parseMediaStoreNotice("content://media/external/video/media/")
        assertTrue(videos.videosCollection)
        assertFalse(videos.imagesCollection)

        val missing = parseMediaStoreNotice(null)
        assertTrue(missing.imagesCollection && missing.videosCollection)
        val blank = parseMediaStoreNotice("")
        assertTrue(blank.imagesCollection && blank.videosCollection)
        val file = parseMediaStoreNotice("content://media/external/file/9")
        assertTrue(file.imagesCollection && file.videosCollection)
    }

    @Test
    fun mergeKeepsFirstSeenIdsAndOrsCollectionFlags() {
        val merged = mergeNotices(
            listOf(
                parseMediaStoreNotice("content://media/external/images/media/7"),
                parseMediaStoreNotice("content://media/external/images/media/7"),
                parseMediaStoreNotice("content://media/external/video/media/8"),
                parseMediaStoreNotice("content://media/external/images/media"),
            ),
        )
        assertEquals(listOf(7L), merged.imageIds)
        assertEquals(listOf(8L), merged.videoIds)
        assertTrue(merged.imagesCollection)
        assertFalse(merged.videosCollection)
    }
}
