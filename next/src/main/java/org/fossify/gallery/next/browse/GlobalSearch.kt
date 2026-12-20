package org.fossify.gallery.next.browse

import java.util.Locale
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind

enum class SearchScope { All, Albums, Files }

enum class SearchSort { Relevance, Name, DateModified, DateTaken, Size }

enum class SearchDateField { Modified, Taken }

data class SearchDateRange(
    val field: SearchDateField,
    val fromMs: Long? = null,
    val toMs: Long? = null,
)

data class SearchFilters(
    val kinds: Set<MediaKind> = emptySet(),
    val albumPaths: Set<String> = emptySet(),
    val favoritesOnly: Boolean = false,
    val dateRange: SearchDateRange? = null,
) {
    val activeCount: Int
        get() = buildList {
            if (kinds.isNotEmpty()) add(1)
            if (albumPaths.isNotEmpty()) add(1)
            if (favoritesOnly) add(1)
            if (dateRange != null && (dateRange.fromMs != null || dateRange.toMs != null)) add(1)
        }.size

    val isEmpty: Boolean get() = activeCount == 0
}

data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.All,
    val filters: SearchFilters = SearchFilters(),
    val sort: SearchSort = SearchSort.Relevance,
)

data class SearchCorpus(
    val albums: List<PresentedAlbum> = emptyList(),
    val items: List<MediaItem> = emptyList(),
    val favoriteFileIds: Set<String> = emptySet(),
    val favoriteFolderPaths: Set<String> = emptySet(),
)

data class HighlightSpan(val start: Int, val end: Int)

data class AlbumHit(
    val album: PresentedAlbum,
    val spans: List<HighlightSpan> = emptyList(),
)

data class FileHit(
    val item: MediaItem,
    val spans: List<HighlightSpan> = emptyList(),
)

data class GlobalSearchResults(
    val albums: List<AlbumHit> = emptyList(),
    val files: List<FileHit> = emptyList(),
) {
    val isEmpty: Boolean get() = albums.isEmpty() && files.isEmpty()
}

/**
 * Searches the visible in-memory library. No index is stored: every call derives hits from
 * the snapshot passed in, so deletes and rescans are reflected immediately.
 *
 * Tokens split on whitespace are ANDed. A token matches either the display name or the path;
 * name matches score higher. Blank queries match nothing.
 */
fun searchLibrary(
    corpus: SearchCorpus,
    state: SearchUiState,
): GlobalSearchResults {
    val query = state.query.trim()
    if (query.isEmpty()) return GlobalSearchResults()
    val tokens = query.lowercase(Locale.ROOT).split(WHITESPACE).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return GlobalSearchResults()
    val phrase = query.lowercase(Locale.ROOT)
    val filters = state.filters
    val albumFilter = filters.albumPaths
    val dateRange = filters.dateRange

    val albumScored = buildList {
        for (album in corpus.albums) {
            if (filters.favoritesOnly && album.path !in corpus.favoriteFolderPaths) continue
            if (albumFilter.isNotEmpty() && album.path !in albumFilter) continue
            if (!passesDate(album.modifiedAt, album.takenAt, dateRange)) continue
            val match = matchEntry(
                name = album.name,
                path = album.path,
                tokens = tokens,
                phrase = phrase,
                bonus = (if (album.path in corpus.favoriteFolderPaths) FavoriteBonus else 0) +
                    (if (album.pinned) PinnedBonus else 0),
            ) ?: continue
            add(ScoredAlbum(album, match.score, match.spans))
        }
    }.sortedWith(albumComparator(state.sort))

    val fileScored = buildList {
        for (item in corpus.items) {
            if (filters.kinds.isNotEmpty() && item.kind !in filters.kinds) continue
            if (albumFilter.isNotEmpty() && item.folderPath !in albumFilter) continue
            if (filters.favoritesOnly && item.id !in corpus.favoriteFileIds) continue
            if (!passesDate(item.modifiedAt, item.takenAt, dateRange)) continue
            val match = matchEntry(
                name = item.displayName,
                path = item.folderPath,
                tokens = tokens,
                phrase = phrase,
                bonus = if (item.id in corpus.favoriteFileIds) FavoriteBonus else 0,
            ) ?: continue
            add(ScoredFile(item, match.score, match.spans))
        }
    }.sortedWith(fileComparator(state.sort))

    return GlobalSearchResults(
        albums = albumScored.map { AlbumHit(it.album, it.spans) },
        files = fileScored.map { FileHit(it.item, it.spans) },
    )
}

private const val FavoriteBonus = 12
private const val PinnedBonus = 6
private val WHITESPACE = Regex("\\s+")

private data class ScoredAlbum(
    val album: PresentedAlbum,
    val score: Int,
    val spans: List<HighlightSpan>,
)

private data class ScoredFile(
    val item: MediaItem,
    val score: Int,
    val spans: List<HighlightSpan>,
)

private data class MatchOutcome(
    val score: Int,
    val spans: List<HighlightSpan>,
)

private fun matchEntry(
    name: String,
    path: String,
    tokens: List<String>,
    phrase: String,
    bonus: Int,
): MatchOutcome? {
    val lowerName = name.lowercase(Locale.ROOT)
    val nameStem = lowerName.substringBeforeLast('.')
    val lowerPath = path.lowercase(Locale.ROOT)
    var score = bonus
    val ranges = ArrayList<IntRange>()
    for (token in tokens) {
        val inName = lowerName.indexOf(token)
        if (inName >= 0) {
            score += when {
                lowerName == token || nameStem == token -> 120
                inName == 0 -> 90
                isWordBoundary(lowerName, inName) -> 70
                else -> 45
            }
            var from = 0
            while (from <= lowerName.length - token.length) {
                val at = lowerName.indexOf(token, from)
                if (at < 0) break
                ranges += at until at + token.length
                from = at + token.length
            }
        } else {
            val inPath = lowerPath.indexOf(token)
            if (inPath < 0) return null
            score += when {
                inPath == 0 -> 35
                isWordBoundary(lowerPath, inPath) -> 28
                else -> 18
            }
        }
    }
    if (lowerName == phrase) score += 100
    return MatchOutcome(score, mergeSpans(ranges))
}

private fun isWordBoundary(text: String, index: Int): Boolean =
    index == 0 || text[index - 1].let { !it.isLetterOrDigit() }

private fun mergeSpans(ranges: List<IntRange>): List<HighlightSpan> {
    if (ranges.isEmpty()) return emptyList()
    val sorted = ranges.sortedBy { it.first }
    val merged = ArrayList<HighlightSpan>(sorted.size)
    var start = sorted.first().first
    var end = sorted.first().last + 1
    for (range in sorted.drop(1)) {
        if (range.first <= end) {
            end = maxOf(end, range.last + 1)
        } else {
            merged += HighlightSpan(start, end)
            start = range.first
            end = range.last + 1
        }
    }
    merged += HighlightSpan(start, end)
    return merged
}

private fun passesDate(modifiedAt: Long, takenAt: Long?, range: SearchDateRange?): Boolean {
    if (range == null) return true
    val value = when (range.field) {
        SearchDateField.Modified -> modifiedAt
        SearchDateField.Taken -> takenAt ?: return false
    }
    if (range.fromMs != null && value < range.fromMs) return false
    if (range.toMs != null && value > range.toMs) return false
    return true
}

private fun albumComparator(sort: SearchSort): Comparator<ScoredAlbum> = when (sort) {
    SearchSort.Relevance -> compareByDescending<ScoredAlbum> { it.score }
        .thenBy { it.album.name.lowercase(Locale.ROOT) }
        .thenBy { it.album.path }
    SearchSort.Name -> Comparator { a, b ->
        val byName = compareNatural(a.album.name, b.album.name)
        if (byName != 0) byName else a.album.path.compareTo(b.album.path)
    }
    SearchSort.DateModified -> compareByDescending<ScoredAlbum> { it.album.modifiedAt }
        .thenBy { it.album.name.lowercase(Locale.ROOT) }
    SearchSort.DateTaken -> compareByDescending<ScoredAlbum> { it.album.takenAt ?: Long.MIN_VALUE }
        .thenBy { it.album.name.lowercase(Locale.ROOT) }
    SearchSort.Size -> compareByDescending<ScoredAlbum> { it.album.sizeBytes }
        .thenBy { it.album.name.lowercase(Locale.ROOT) }
}

private fun fileComparator(sort: SearchSort): Comparator<ScoredFile> = when (sort) {
    SearchSort.Relevance -> compareByDescending<ScoredFile> { it.score }
        .thenBy { it.item.displayName.lowercase(Locale.ROOT) }
        .thenBy { it.item.id }
    SearchSort.Name -> Comparator { a, b ->
        val byName = compareNatural(a.item.displayName, b.item.displayName)
        if (byName != 0) byName else a.item.id.compareTo(b.item.id)
    }
    SearchSort.DateModified -> compareByDescending<ScoredFile> { it.item.modifiedAt }
        .thenBy { it.item.displayName.lowercase(Locale.ROOT) }
    SearchSort.DateTaken -> compareByDescending<ScoredFile> { it.item.takenAt ?: Long.MIN_VALUE }
        .thenBy { it.item.displayName.lowercase(Locale.ROOT) }
    SearchSort.Size -> compareByDescending<ScoredFile> { it.item.sizeBytes }
        .thenBy { it.item.displayName.lowercase(Locale.ROOT) }
}
