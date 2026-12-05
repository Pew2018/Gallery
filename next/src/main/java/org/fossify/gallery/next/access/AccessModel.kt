package org.fossify.gallery.next.access

enum class AccessLevel {
    None,
    Partial,
    Media,
    AllFiles,
}

/** Ordinary media-library visibility. [AccessLevel.AllFiles] includes it. */
val AccessLevel.canReadOrdinaryMedia: Boolean
    get() = this == AccessLevel.Media || this == AccessLevel.AllFiles

data class AccessSnapshot(
    val level: AccessLevel,
    val canReadMediaLocation: Boolean,
)

/**
 * Platform grant facts sampled by the Android reader.
 * Callers outside this mapping should consume [AccessSnapshot] only.
 */
data class AccessGrants(
    val sdkInt: Int,
    val readMediaImages: Boolean,
    val readMediaVideo: Boolean,
    val readMediaVisualUserSelected: Boolean,
    val readExternalStorage: Boolean,
    val manageExternalStorage: Boolean,
    val accessMediaLocation: Boolean,
)

/**
 * Priority is AllFiles, Media, Partial, None.
 *
 * [AccessGrants.manageExternalStorage] counts only on API 30+.
 * API 26–28 treats storage read as AllFiles, because legacy storage includes `.nomedia`.
 * API 29–32 treats storage read as Media.
 * API 33+ needs both image and video grants for Media. One of those two, or selected
 * photos on API 34+, is Partial. The selected-photos flag is ignored below API 34.
 * Location access never changes the level.
 */
fun mapAccess(grants: AccessGrants): AccessSnapshot {
    return AccessSnapshot(
        level = resolveLevel(grants),
        canReadMediaLocation = grants.accessMediaLocation,
    )
}

private fun resolveLevel(grants: AccessGrants): AccessLevel {
    val sdk = grants.sdkInt
    if (sdk >= 30 && grants.manageExternalStorage) {
        return AccessLevel.AllFiles
    }
    if (sdk <= 28) {
        return if (grants.readExternalStorage) AccessLevel.AllFiles else AccessLevel.None
    }
    if (sdk <= 32) {
        return if (grants.readExternalStorage) AccessLevel.Media else AccessLevel.None
    }
    if (grants.readMediaImages && grants.readMediaVideo) {
        return AccessLevel.Media
    }
    val selectedPhotos = sdk >= 34 && grants.readMediaVisualUserSelected
    val oneMediaType = grants.readMediaImages || grants.readMediaVideo
    if (selectedPhotos || oneMediaType) {
        return AccessLevel.Partial
    }
    return AccessLevel.None
}
