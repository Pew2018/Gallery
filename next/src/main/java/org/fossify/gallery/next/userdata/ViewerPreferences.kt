package org.fossify.gallery.next.userdata

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ViewerOrientationMode {
    FollowSystem,
    FollowDevice,
    AspectRatio,
    Portrait,
    Landscape,
    ReverseLandscape,
}

/**
 * Mat behind the video. [FollowTheme] keeps the page surface the viewer has always
 * painted, [Dark] swaps in the scheme's darkest stage, [Black] is a fixed black
 * matte for people who prefer the classic player look.
 */
enum class VideoBackgroundMode {
    FollowTheme,
    Dark,
    Black,
}

data class ViewerPrefs(
    val allowZoom: Boolean = true,
    val allowDoubleTap: Boolean = true,
    val allowOneToOne: Boolean = true,
    val allowRotate: Boolean = true,
    val allowSwipeDownClose: Boolean = true,
    val orientation: ViewerOrientationMode = ViewerOrientationMode.FollowSystem,
    val maxBrightness: Boolean = false,
    val keepScreenOn: Boolean = false,
    val showInCutout: Boolean = false,
    val useSystemVideoPlayer: Boolean = false,
    val videoAutostart: Boolean = true,
    val videoLoop: Boolean = false,
    val videoMuted: Boolean = false,
    val videoBackground: VideoBackgroundMode = VideoBackgroundMode.FollowTheme,
)

class ViewerPreferences(
    private val dataStore: DataStore<Preferences>,
) {
    val prefs: Flow<ViewerPrefs> = dataStore.data.map { it.toViewerPrefs() }

    suspend fun update(transform: (ViewerPrefs) -> ViewerPrefs) {
        dataStore.edit { prefs ->
            val current = prefs.toViewerPrefs()
            val next = transform(current)
            prefs[KEY_ZOOM] = next.allowZoom
            prefs[KEY_DOUBLE_TAP] = next.allowDoubleTap
            prefs[KEY_ONE_TO_ONE] = next.allowOneToOne
            prefs[KEY_ROTATE] = next.allowRotate
            prefs[KEY_SWIPE_DOWN] = next.allowSwipeDownClose
            prefs[KEY_ORIENTATION] = next.orientation.name
            prefs[KEY_MAX_BRIGHTNESS] = next.maxBrightness
            prefs[KEY_KEEP_SCREEN_ON] = next.keepScreenOn
            prefs[KEY_CUTOUT] = next.showInCutout
            prefs[KEY_SYSTEM_VIDEO] = next.useSystemVideoPlayer
            prefs[KEY_VIDEO_AUTOSTART] = next.videoAutostart
            prefs[KEY_VIDEO_LOOP] = next.videoLoop
            prefs[KEY_VIDEO_MUTED] = next.videoMuted
            prefs[KEY_VIDEO_BACKGROUND] = next.videoBackground.name
        }
    }

    companion object {
        const val DATASTORE_NAME = "viewer"
        val KEY_ZOOM = booleanPreferencesKey("zoom")
        val KEY_DOUBLE_TAP = booleanPreferencesKey("double_tap")
        val KEY_ONE_TO_ONE = booleanPreferencesKey("one_to_one")
        val KEY_ROTATE = booleanPreferencesKey("rotate")
        val KEY_SWIPE_DOWN = booleanPreferencesKey("swipe_down")
        val KEY_ORIENTATION = stringPreferencesKey("orientation")
        val KEY_MAX_BRIGHTNESS = booleanPreferencesKey("max_brightness")
        val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val KEY_CUTOUT = booleanPreferencesKey("cutout")
        val KEY_SYSTEM_VIDEO = booleanPreferencesKey("system_video")
        val KEY_VIDEO_AUTOSTART = booleanPreferencesKey("video_autostart")
        val KEY_VIDEO_LOOP = booleanPreferencesKey("video_loop")
        val KEY_VIDEO_MUTED = booleanPreferencesKey("video_muted")
        val KEY_VIDEO_BACKGROUND = stringPreferencesKey("video_background")
    }
}

fun Preferences.toViewerPrefs(): ViewerPrefs {
    val orientation = runCatching {
        ViewerOrientationMode.valueOf(
            this[ViewerPreferences.KEY_ORIENTATION] ?: ViewerOrientationMode.FollowSystem.name,
        )
    }.getOrDefault(ViewerOrientationMode.FollowSystem)
    return ViewerPrefs(
        allowZoom = this[ViewerPreferences.KEY_ZOOM] ?: true,
        allowDoubleTap = this[ViewerPreferences.KEY_DOUBLE_TAP] ?: true,
        allowOneToOne = this[ViewerPreferences.KEY_ONE_TO_ONE] ?: true,
        allowRotate = this[ViewerPreferences.KEY_ROTATE] ?: true,
        allowSwipeDownClose = this[ViewerPreferences.KEY_SWIPE_DOWN] ?: true,
        orientation = orientation,
        maxBrightness = this[ViewerPreferences.KEY_MAX_BRIGHTNESS] ?: false,
        keepScreenOn = this[ViewerPreferences.KEY_KEEP_SCREEN_ON] ?: false,
        showInCutout = this[ViewerPreferences.KEY_CUTOUT] ?: false,
        useSystemVideoPlayer = this[ViewerPreferences.KEY_SYSTEM_VIDEO] ?: false,
        videoAutostart = this[ViewerPreferences.KEY_VIDEO_AUTOSTART] ?: true,
        videoLoop = this[ViewerPreferences.KEY_VIDEO_LOOP] ?: false,
        videoMuted = this[ViewerPreferences.KEY_VIDEO_MUTED] ?: false,
        videoBackground = videoBackgroundModeOf(this[ViewerPreferences.KEY_VIDEO_BACKGROUND]),
    )
}

/**
 * Stored as an enum name. An unknown or missing value falls back to [FollowTheme]
 * so a hand edited or downgraded preference file still opens a working viewer.
 */
fun videoBackgroundModeOf(name: String?): VideoBackgroundMode =
    runCatching { VideoBackgroundMode.valueOf(name.orEmpty()) }
        .getOrDefault(VideoBackgroundMode.FollowTheme)
