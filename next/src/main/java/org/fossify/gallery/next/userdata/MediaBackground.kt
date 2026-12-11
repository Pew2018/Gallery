package org.fossify.gallery.next.userdata

/**
 * Matte behind full-screen media browsing. [FollowTheme] keeps the page surface,
 * [Dark] swaps in the scheme's darkest stage, [Black] is a fixed black matte.
 *
 * The setting used to be video only (`video_background`); it now covers the whole
 * viewer, so the enum and the storage moved out of [ViewerPrefs].
 */
enum class MediaBackgroundMode {
    FollowTheme,
    Dark,
    Black,
}

/** Empty means "never chosen": the legacy video value is adopted once, see [adoptLegacyMediaBackground]. */
const val MEDIA_BACKGROUND_UNSET = ""

/**
 * An unknown or missing name falls back to [MediaBackgroundMode.FollowTheme] so a
 * hand edited file or a downgraded build still opens a working viewer.
 */
fun mediaBackgroundModeOf(name: String?): MediaBackgroundMode =
    runCatching { MediaBackgroundMode.valueOf(name.orEmpty()) }
        .getOrDefault(MediaBackgroundMode.FollowTheme)

/** Stored form of a chosen mode; never [MEDIA_BACKGROUND_UNSET]. */
fun mediaBackgroundStored(mode: MediaBackgroundMode): String = mode.name

/**
 * Whether the matte reads as dark in this theme. Drives chrome colours, the status
 * bar icon appearance and thumbnail placeholders, so it is the one decision worth
 * testing on its own.
 */
fun backdropIsDark(mode: MediaBackgroundMode, themeIsDark: Boolean): Boolean = when (mode) {
    MediaBackgroundMode.FollowTheme -> themeIsDark
    MediaBackgroundMode.Dark -> true
    MediaBackgroundMode.Black -> true
}

/**
 * One-shot migration from the old viewer key: only an unset value adopts the legacy
 * mode, so a user who later picks "follow theme" is not migrated again.
 */
fun adoptLegacyMediaBackground(
    settings: AppSettingsFile,
    legacy: MediaBackgroundMode?,
): AppSettingsFile = if (settings.mediaBackground.isNotBlank() || legacy == null) {
    settings
} else {
    settings.copy(mediaBackground = mediaBackgroundStored(legacy))
}
