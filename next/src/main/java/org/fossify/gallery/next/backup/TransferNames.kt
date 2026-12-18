package org.fossify.gallery.next.backup

/** User-facing interchange entry names. One category per file. */
const val ENTRY_FAVORITE_MEDIA = "favorite-media.txt"
const val ENTRY_FAVORITE_FOLDERS = "favorite-folders.json"
const val ENTRY_SETTINGS_APPEARANCE = "settings-appearance.json"
const val ENTRY_SETTINGS_BROWSE = "settings-browse.json"
const val ENTRY_SETTINGS_CONTENT_SORT = "settings-content-sort.json"
const val ENTRY_SETTINGS_VIEWER = "settings-viewer.json"
const val ENTRY_SETTINGS_DIAGNOSTICS = "settings-diagnostics.json"
const val ENTRY_FAVORITE_FOLDER_VIEW = "favorite-folder-view.json"
const val ENTRY_FOLDER_STATE = "folder-state.json"
const val ENTRY_PHOTO_CONFIGS = "photo-configs.json"

val TRANSFER_ENTRIES: List<String> = listOf(
    ENTRY_FAVORITE_MEDIA,
    ENTRY_FAVORITE_FOLDERS,
    ENTRY_SETTINGS_APPEARANCE,
    ENTRY_SETTINGS_BROWSE,
    ENTRY_SETTINGS_CONTENT_SORT,
    ENTRY_SETTINGS_VIEWER,
    ENTRY_SETTINGS_DIAGNOSTICS,
    ENTRY_FAVORITE_FOLDER_VIEW,
    ENTRY_FOLDER_STATE,
    ENTRY_PHOTO_CONFIGS,
)

val ALLOWED_TRANSFER_ENTRIES: Set<String> = TRANSFER_ENTRIES.toSet()

const val FORMAT_FAVORITE_FOLDERS = "fossify-gallery-favorite-folders"
const val FORMAT_SETTINGS_APPEARANCE = "fossify-gallery-settings-appearance"
const val FORMAT_SETTINGS_BROWSE = "fossify-gallery-settings-browse"
const val FORMAT_SETTINGS_CONTENT_SORT = "fossify-gallery-settings-content-sort"
const val FORMAT_SETTINGS_VIEWER = "fossify-gallery-settings-viewer"
const val FORMAT_SETTINGS_DIAGNOSTICS = "fossify-gallery-settings-diagnostics"
const val FORMAT_FAVORITE_FOLDER_VIEW = "fossify-gallery-favorite-folder-view"
const val FORMAT_FOLDER_STATE = "fossify-gallery-folder-state"
const val FORMAT_PHOTO_CONFIGS = "fossify-gallery-photo-configs"

const val TRANSFER_VERSION = 1
