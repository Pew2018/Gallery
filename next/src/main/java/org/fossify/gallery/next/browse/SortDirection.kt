package org.fossify.gallery.next.browse

/**
 * What the sort menu should persist after the user picks a mode.
 * Random's second tap is [Reshuffle]. Custom and a first Random pick store no direction.
 * Every other mode keeps the current direction when picked again (flipped) and otherwise
 * starts from [defaultAlbumSortDescending] / [defaultContentSortDescending].
 */
sealed interface SortDirectionDecision {
    data class Apply(val descending: Boolean) : SortDirectionDecision
    data object Reshuffle : SortDirectionDecision
}

fun albumSortAllowsDirection(mode: AlbumSortMode): Boolean =
    mode != AlbumSortMode.Random && mode != AlbumSortMode.Custom

fun contentSortAllowsDirection(mode: ContentSortMode): Boolean =
    mode != ContentSortMode.Random

/** Size, modified time, taken time, and album count start descending. Names and paths start ascending. */
fun defaultAlbumSortDescending(mode: AlbumSortMode): Boolean = when (mode) {
    AlbumSortMode.Size,
    AlbumSortMode.DateModified,
    AlbumSortMode.DateTaken,
    AlbumSortMode.Count,
    -> true
    else -> false
}

/** Same defaults as albums, without count. Date modified is the stand-in for "added date". */
fun defaultContentSortDescending(mode: ContentSortMode): Boolean = when (mode) {
    ContentSortMode.Size,
    ContentSortMode.DateModified,
    ContentSortMode.DateTaken,
    -> true
    else -> false
}

fun albumSortDirectionDecision(
    current: AlbumSortMode,
    currentDescending: Boolean,
    picked: AlbumSortMode,
): SortDirectionDecision = sortDirectionDecision(
    sameMode = current == picked,
    currentDescending = currentDescending,
    allowsDirection = albumSortAllowsDirection(picked),
    defaultDescending = defaultAlbumSortDescending(picked),
    reshuffle = picked == AlbumSortMode.Random && current == AlbumSortMode.Random,
)

fun contentSortDirectionDecision(
    current: ContentSortMode,
    currentDescending: Boolean,
    picked: ContentSortMode,
): SortDirectionDecision = sortDirectionDecision(
    sameMode = current == picked,
    currentDescending = currentDescending,
    allowsDirection = contentSortAllowsDirection(picked),
    defaultDescending = defaultContentSortDescending(picked),
    reshuffle = picked == ContentSortMode.Random && current == ContentSortMode.Random,
)

private fun sortDirectionDecision(
    sameMode: Boolean,
    currentDescending: Boolean,
    allowsDirection: Boolean,
    defaultDescending: Boolean,
    reshuffle: Boolean,
): SortDirectionDecision {
    if (reshuffle) return SortDirectionDecision.Reshuffle
    if (!allowsDirection) return SortDirectionDecision.Apply(descending = false)
    val descending = if (sameMode) !currentDescending else defaultDescending
    return SortDirectionDecision.Apply(descending)
}
