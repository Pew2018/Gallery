package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SortDirectionTest {

    @Test
    fun albumModesExceptRandomAndCustomCanChooseEitherDirection() {
        val directional = AlbumSortMode.entries.filter { albumSortAllowsDirection(it) }
        assertEquals(
            listOf(
                AlbumSortMode.Name,
                AlbumSortMode.NameNumeric,
                AlbumSortMode.Path,
                AlbumSortMode.PathNumeric,
                AlbumSortMode.Size,
                AlbumSortMode.DateModified,
                AlbumSortMode.DateTaken,
                AlbumSortMode.Count,
            ),
            directional,
        )
        assertFalse(albumSortAllowsDirection(AlbumSortMode.Random))
        assertFalse(albumSortAllowsDirection(AlbumSortMode.Custom))
    }

    @Test
    fun contentModesExceptRandomCanChooseEitherDirection() {
        val directional = ContentSortMode.entries.filter { contentSortAllowsDirection(it) }
        assertEquals(
            listOf(
                ContentSortMode.Name,
                ContentSortMode.NameNumeric,
                ContentSortMode.Path,
                ContentSortMode.PathNumeric,
                ContentSortMode.Size,
                ContentSortMode.DateModified,
                ContentSortMode.DateTaken,
            ),
            directional,
        )
        assertFalse(contentSortAllowsDirection(ContentSortMode.Random))
    }

    @Test
    fun pickingTheCurrentAlbumModeTogglesAndANewModeUsesItsDefault() {
        assertEquals(
            SortDirectionDecision.Apply(true),
            albumSortDirectionDecision(AlbumSortMode.Name, false, AlbumSortMode.Name),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            albumSortDirectionDecision(AlbumSortMode.Name, true, AlbumSortMode.Name),
        )
        assertEquals(
            SortDirectionDecision.Apply(true),
            albumSortDirectionDecision(AlbumSortMode.Name, true, AlbumSortMode.Size),
        )
        assertEquals(
            SortDirectionDecision.Apply(true),
            albumSortDirectionDecision(AlbumSortMode.Path, false, AlbumSortMode.DateTaken),
        )
        assertEquals(
            SortDirectionDecision.Apply(true),
            albumSortDirectionDecision(AlbumSortMode.Name, false, AlbumSortMode.Count),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            albumSortDirectionDecision(AlbumSortMode.Size, true, AlbumSortMode.NameNumeric),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            albumSortDirectionDecision(AlbumSortMode.DateModified, true, AlbumSortMode.PathNumeric),
        )
        assertTrue(defaultAlbumSortDescending(AlbumSortMode.DateModified))
        assertFalse(defaultAlbumSortDescending(AlbumSortMode.Path))
    }

    @Test
    fun pickingTheCurrentContentModeTogglesAndANewModeUsesItsDefault() {
        assertEquals(
            SortDirectionDecision.Apply(false),
            contentSortDirectionDecision(ContentSortMode.DateModified, true, ContentSortMode.DateModified),
        )
        assertEquals(
            SortDirectionDecision.Apply(true),
            contentSortDirectionDecision(ContentSortMode.Name, false, ContentSortMode.DateTaken),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            contentSortDirectionDecision(ContentSortMode.Size, true, ContentSortMode.Name),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            contentSortDirectionDecision(ContentSortMode.DateTaken, true, ContentSortMode.Path),
        )
        assertFalse(defaultContentSortDescending(ContentSortMode.NameNumeric))
        assertFalse(defaultContentSortDescending(ContentSortMode.PathNumeric))
    }

    @Test
    fun randomReshufflesOnlyWhenPickedAgainAndCustomNeverStoresADirection() {
        assertEquals(
            SortDirectionDecision.Reshuffle,
            albumSortDirectionDecision(AlbumSortMode.Random, false, AlbumSortMode.Random),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            albumSortDirectionDecision(AlbumSortMode.Name, true, AlbumSortMode.Random),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            albumSortDirectionDecision(AlbumSortMode.Name, true, AlbumSortMode.Custom),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            albumSortDirectionDecision(AlbumSortMode.Custom, false, AlbumSortMode.Custom),
        )
        assertEquals(
            SortDirectionDecision.Reshuffle,
            contentSortDirectionDecision(ContentSortMode.Random, false, ContentSortMode.Random),
        )
        assertEquals(
            SortDirectionDecision.Apply(false),
            contentSortDirectionDecision(ContentSortMode.DateModified, true, ContentSortMode.Random),
        )
    }
}
