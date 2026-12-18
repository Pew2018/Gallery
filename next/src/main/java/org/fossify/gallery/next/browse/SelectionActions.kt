package org.fossify.gallery.next.browse

/**
 * Which actions a selection may offer, and which of them the sheet shows.
 *
 * The rule set used to live inside the `when` branches of the grid and of the overflow menu,
 * where "rename shows for one item", "rotate is photo-only" and the recycle-bin exclusions
 * were three separate decisions that drifted apart. Pure so it can be tested, and shared by
 * the top bar and the sheet.
 */
data class SelectionActionContext(
    /** Media selected on the page (folders are counted separately). */
    val images: Int,
    val videos: Int,
    val folders: Int,
    val isRecycleBin: Boolean,
    /** True when the current page is the album list, not a media grid. */
    val albumPage: Boolean = false,
    /** A still that rotate and resize cannot rewrite (HEIC, GIF, RAW, SVG, …). */
    val hasUnsupportedStill: Boolean = false,
) {
    val mediaCount: Int get() = images + videos
    val total: Int get() = images + videos + folders
    val hasVideo: Boolean get() = videos > 0
    val onlyFolders: Boolean get() = folders > 0 && mediaCount == 0
}

/** Everything the sheet could show, grouped. Disabled entries are kept with a reason. */
data class SelectionActions(
    val select: List<ContentShortcutAction> = emptyList(),
    val transfer: List<ContentShortcutAction> = emptyList(),
    val edit: List<ContentShortcutAction> = emptyList(),
    val info: List<ContentShortcutAction> = emptyList(),
    val danger: List<ContentShortcutAction> = emptyList(),
    /** How many photo-only actions the presence of a video hid. */
    val hiddenByVideo: Int = 0,
    val canSelectAll: Boolean = false,
)

/**
 * Actions for media selections.
 *
 * Photo-only actions disappear (not grey out) when a video is selected, and the sheet says how
 * many were hidden; rename and the single-item entries need exactly one item. The recycle bin
 * only offers restore and delete.
 */
fun mediaSelectionActions(ctx: SelectionActionContext): SelectionActions {
    if (ctx.isRecycleBin) {
        // Restoring is the safe, recoverable action and stays in the primary group.
        return SelectionActions(
            transfer = listOf(ContentShortcutAction.Restore),
            danger = listOf(ContentShortcutAction.Delete),
            canSelectAll = true,
        )
    }
    if (ctx.mediaCount == 0) {
        return SelectionActions()
    }
    val single = ctx.mediaCount == 1
    val hidden = if (ctx.hasVideo) 3 else 0

    val transfer = buildList {
        // Transfer actions move the whole selection; a mixed selection is fine because the
        // file system does not care about kinds.
        add(ContentShortcutAction.Copy)
        add(ContentShortcutAction.Move)
        add(ContentShortcutAction.Share)
        if (single) add(ContentShortcutAction.OpenWith)
        // "Copy path" is the same family (hand the item to somewhere else) and, on a
        // multi-selection, the only row the info group had left. A one-row group read as a
        // hole between two clusters.
        add(ContentShortcutAction.CopyClipboard)
    }
    val edit = buildList {
        // These four rewrite pixels or EXIF, so they only exist when every item is a still.
        if (!ctx.hasVideo) {
            if (!ctx.hasUnsupportedStill) {
                add(ContentShortcutAction.Rotate)
                add(ContentShortcutAction.Resize)
            }
            add(ContentShortcutAction.FixTakenAt)
        }
        if (single) add(ContentShortcutAction.Rename)
    }
    val info = buildList {
        if (single) add(ContentShortcutAction.SetAs)
        if (single) add(ContentShortcutAction.Print)
        if (single) add(ContentShortcutAction.Shortcut)
        add(ContentShortcutAction.Favorite)
    }
    return SelectionActions(
        transfer = transfer,
        edit = edit,
        info = info,
        danger = listOf(ContentShortcutAction.Delete),
        hiddenByVideo = hidden,
        canSelectAll = true,
    )
}

/**
 * Actions for album selections. Albums can be copied, moved, hidden, excluded and deleted;
 * the per-album menu (pin, custom order, delete-empty, properties) stays in the album menu,
 * because those are single-album operations.
 */
fun folderSelectionActions(ctx: SelectionActionContext): SelectionActions {
    if (ctx.folders == 0) return SelectionActions()
    return SelectionActions(
        transfer = listOf(ContentShortcutAction.Copy, ContentShortcutAction.Move),
        info = listOf(ContentShortcutAction.Favorite),
        danger = listOf(ContentShortcutAction.Delete),
        canSelectAll = true,
    )
}

fun selectionActionsFor(ctx: SelectionActionContext): SelectionActions =
    if (ctx.albumPage || ctx.onlyFolders) folderSelectionActions(ctx) else mediaSelectionActions(ctx)

/** Actions that stay on the top bar itself; everything else lives in the sheet. */
val PRIMARY_SELECTION_ACTIONS: List<ContentShortcutAction> = listOf(
    ContentShortcutAction.Favorite,
    ContentShortcutAction.Delete,
)
