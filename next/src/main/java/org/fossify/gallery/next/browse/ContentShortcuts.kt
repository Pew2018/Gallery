package org.fossify.gallery.next.browse

/** Implemented multi-select actions that may appear as toolbar shortcuts. */
enum class ContentShortcutAction {
    Share,
    Delete,
    Restore,
    OpenWith,
    SetAs,
    CopyClipboard,
    Copy,
    Move,
    Rename,
    Print,
    Shortcut,
    Rotate,
    Resize,
    FixTakenAt,
    Favorite,
}

const val MAX_CONTENT_SHORTCUTS = 5

val DEFAULT_CONTENT_SHORTCUTS: List<ContentShortcutAction> = listOf(
    ContentShortcutAction.Share,
    ContentShortcutAction.Delete,
    ContentShortcutAction.Copy,
    ContentShortcutAction.Move,
    ContentShortcutAction.Favorite,
)

val DEFAULT_RECYCLE_SHORTCUTS: List<ContentShortcutAction> = listOf(
    ContentShortcutAction.Restore,
    ContentShortcutAction.Delete,
)

/**
 * Parses a comma-separated list of action names. Unknown ids are dropped.
 * Returns [defaults] when [raw] is null or blank after filtering.
 * If more than [MAX_CONTENT_SHORTCUTS] valid names remain, keeps only the first five.
 */
fun parseContentShortcuts(
    raw: String?,
    defaults: List<ContentShortcutAction> = DEFAULT_CONTENT_SHORTCUTS,
): List<ContentShortcutAction> {
    if (raw.isNullOrBlank()) return defaults
    val parsed = raw.split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { name -> runCatching { ContentShortcutAction.valueOf(name) }.getOrNull() }
        .distinct()
    if (parsed.isEmpty()) return defaults
    return parsed.take(MAX_CONTENT_SHORTCUTS)
}

fun encodeContentShortcuts(actions: List<ContentShortcutAction>): String =
    actions.joinToString(",") { it.name }

/**
 * Returns sanitized list of at most five distinct actions, or null if [actions] has more than five
 * entries before truncation (caller must refuse to save).
 */
fun sanitizeContentShortcutsForSave(actions: List<ContentShortcutAction>): List<ContentShortcutAction>? {
    val distinct = actions.distinct()
    if (distinct.size > MAX_CONTENT_SHORTCUTS) return null
    return distinct
}

fun shortcutsApplicable(
    actions: List<ContentShortcutAction>,
    isRecycleBin: Boolean,
): List<ContentShortcutAction> {
    return actions.filter { action ->
        when (action) {
            ContentShortcutAction.Restore -> isRecycleBin
            ContentShortcutAction.Share,
            ContentShortcutAction.OpenWith,
            ContentShortcutAction.SetAs,
            ContentShortcutAction.CopyClipboard,
            ContentShortcutAction.Copy,
            ContentShortcutAction.Move,
            ContentShortcutAction.Rename,
            ContentShortcutAction.Print,
            ContentShortcutAction.Shortcut,
            ContentShortcutAction.Rotate,
            ContentShortcutAction.Resize,
            ContentShortcutAction.FixTakenAt,
            ContentShortcutAction.Favorite,
            -> !isRecycleBin
            ContentShortcutAction.Delete -> true
        }
    }
}

/** Resolves toolbar shortcuts for the current folder, using recycle defaults when unset. */
fun effectiveContentShortcuts(
    stored: List<ContentShortcutAction>,
    isRecycleBin: Boolean,
): List<ContentShortcutAction> {
    val source = if (isRecycleBin && stored == DEFAULT_CONTENT_SHORTCUTS) {
        DEFAULT_RECYCLE_SHORTCUTS
    } else {
        stored
    }
    return shortcutsApplicable(source, isRecycleBin)
}
