package org.fossify.gallery.next.backup

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.userdata.AppSettingsFile
import org.fossify.gallery.next.userdata.MediaBackgroundMode
import org.fossify.gallery.next.userdata.FavoriteFolderAdded
import org.fossify.gallery.next.userdata.FavoriteFolderPrefs
import org.fossify.gallery.next.userdata.FileFavoriteStore
import org.fossify.gallery.next.userdata.UI_MODE_DARK
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.viewer.FrameExportLocation
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.userdata.FolderUserRecord
import org.fossify.gallery.next.userdata.FolderUserState
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.PhotoSource
import org.fossify.gallery.next.userdata.PhotoSourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UserTransferTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun favoriteMediaTxtRoundTrip() {
        val paths = listOf(
            "/storage/emulated/0/HINr2q3aAAAzaq8.jpeg",
            "/storage/emulated/0/HKAwG13awAAzi2d.jpeg",
        )
        val bytes = encodeFavoriteMedia(paths)
        val text = bytes.toString(Charsets.UTF_8)
        assertTrue(text.contains(paths[0]))
        assertEquals(paths, decodeFavoriteMedia(bytes))
        assertEquals(paths, decodeFavoriteMedia("$text\n\n".toByteArray()))
    }

    @Test
    fun favoriteFoldersJsonMatchesSampleShape() {
        val folders = listOf(
            FavoriteFolderEntry("/storage/emulated/0/DCIM/Camera", 1795185011943),
            FavoriteFolderEntry("/storage/emulated/0/Pictures/screenshots", 1795185019724),
        )
        val bytes = encodeFavoriteFolders(folders)
        val decoded = decodeFavoriteFolders(bytes)
        assertEquals(folders, decoded)
        val json = bytes.toString(Charsets.UTF_8)
        assertTrue(json.contains("\"format\":\"fossify-gallery-favorite-folders\""))
        assertTrue(json.contains("\"version\":1"))
    }

    @Test
    fun badFavoriteFoldersLeavesStoreUntouched() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFile("/sdcard/a.jpg", true)
        store.setFolder("/sdcard/DCIM", true)
        val beforeFiles = store.state.value.files
        val beforeFolders = store.state.value.folders

        val result = runBlocking {
            applyTransferEntries(
                mapOf(ENTRY_FAVORITE_FOLDERS to """{"format":"nope","version":1,"folders":[]}""".toByteArray()),
            ) { kind, bytes ->
                if (kind == TransferKind.FavoriteFolders) {
                    store.replaceFolders(
                        decodeFavoriteFolders(bytes).map {
                            FavoriteFolderAdded(it.path, it.addedAt)
                        },
                    )
                }
            }
        }
        assertTrue(result is TransferApplyResult.Failure)
        assertEquals(beforeFiles, FileFavoriteStore(dir).state.value.files)
        assertEquals(beforeFolders, FileFavoriteStore(dir).state.value.folders)
    }

    @Test
    fun zipRoundTripExportsIndependentFiles() {
        val snapshot = TransferSnapshot(
            favoriteMedia = listOf("/sdcard/a.jpg", "/sdcard/b.jpg"),
            favoriteFolders = listOf(FavoriteFolderEntry("/sdcard/DCIM", 100L)),
            appearance = AppSettingsFile(
                uiModeNight = UI_MODE_DARK,
                language = "zh-rCN",
                mediaBackground = MediaBackgroundMode.Dark.name,
                showScanBar = false,
            ),
            navSlots = listOf(HomeNavSlot.Albums, HomeNavSlot.Favorites),
            albumSort = AlbumSortMode.DateModified,
            albumSortDescending = true,
            contentSort = listOf(
                ContentSortLocation("__all__", "DateTaken", true),
            ),
            viewer = ViewerPrefs(allowZoom = false, videoMuted = true),
            diagnosticsEnabled = false,
        )
        val zip = buildTransferZip(snapshot)
        val entries = readZip(zip)
        assertEquals(ALLOWED_TRANSFER_ENTRIES, entries.keys)
        assertEquals(snapshot.favoriteMedia, decodeFavoriteMedia(entries.getValue(ENTRY_FAVORITE_MEDIA)))
        assertEquals(1, decodeFavoriteFolders(entries.getValue(ENTRY_FAVORITE_FOLDERS)).size)
        assertEquals(UI_MODE_DARK, decodeAppearanceTransfer(entries.getValue(ENTRY_SETTINGS_APPEARANCE)).uiModeNight)
        val appearance = decodeAppearanceTransfer(entries.getValue(ENTRY_SETTINGS_APPEARANCE))
        assertEquals(MediaBackgroundMode.Dark.name, appearance.mediaBackground)
        assertFalse(appearance.showScanBar)
        assertEquals(
            listOf(HomeNavSlot.Albums, HomeNavSlot.Favorites),
            browseNavSlots(decodeBrowseTransfer(entries.getValue(ENTRY_SETTINGS_BROWSE))),
        )
        assertEquals(1, decodeContentSortTransfer(entries.getValue(ENTRY_SETTINGS_CONTENT_SORT)).locations.size)
        assertFalse(decodeViewerTransfer(entries.getValue(ENTRY_SETTINGS_VIEWER)).allowZoom)
        assertFalse(decodeDiagnosticsTransfer(entries.getValue(ENTRY_SETTINGS_DIAGNOSTICS)))
    }

    @Test
    fun singleKindExportDoesNotPackZip() {
        val snapshot = TransferSnapshot(
            favoriteMedia = listOf("/sdcard/only.jpg"),
            navSlots = DEFAULT_NAV_SLOTS,
        )
        val bytes = encodeKind(TransferKind.FavoriteMedia, snapshot)
        assertFalse(bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte())
        assertEquals(listOf("/sdcard/only.jpg"), decodeFavoriteMedia(bytes))
    }

    @Test
    fun settingsCategoryExportsOnlySettingsEntries() {
        val snapshot = TransferSnapshot(
            favoriteMedia = listOf("/sdcard/a.jpg"),
            favoriteFolders = listOf(FavoriteFolderEntry("/sdcard/DCIM", 1L)),
            appearance = AppSettingsFile(language = "zh-rCN"),
            viewer = ViewerPrefs(allowZoom = false),
            diagnosticsEnabled = false,
        )
        val zip = buildTransferZip(snapshot, TransferPickCategory.Settings.kinds())
        val entries = readZip(zip)
        assertEquals(SETTINGS_TRANSFER_KINDS.map { it.entryName }.toSet(), entries.keys)
        assertTrue(previewTransfer(zip).includesSettings)
        assertEquals(null, previewTransfer(zip).favoriteMediaCount)
    }

    @Test
    fun scopedImportKeepsOnlyRequestedCategory() {
        val snapshot = TransferSnapshot(
            favoriteMedia = listOf("/sdcard/a.jpg"),
            appearance = AppSettingsFile(language = "zh-rCN"),
            viewer = ViewerPrefs(videoMuted = true),
            diagnosticsEnabled = true,
        )
        val zip = buildTransferZip(snapshot)
        val parsed = parseTransferBytes(zip)
        val settingsOnly = parsed.scopedTo(TransferPickCategory.Settings.kinds())
        assertTrue(settingsOnly != null)
        assertTrue(settingsOnly!!.preview.includesSettings)
        assertEquals(null, settingsOnly.preview.favoriteMediaCount)
        assertFalse(settingsOnly.entries.containsKey(ENTRY_FAVORITE_MEDIA))

        val mediaOnly = parsed.scopedTo(TransferPickCategory.FavoriteMedia.kinds())
        assertEquals(setOf(TransferKind.FavoriteMedia), mediaOnly!!.preview.kinds)

        val noFoldersZip = buildTransferZip(
            snapshot,
            setOf(TransferKind.FavoriteMedia) + SETTINGS_TRANSFER_KINDS,
        )
        assertEquals(
            null,
            parseTransferBytes(noFoldersZip).scopedTo(TransferPickCategory.FavoriteFolders.kinds()),
        )
    }

    @Test
    fun importZipAppliesValidAndSkipsCorruptKind() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFile("/sdcard/keep.jpg", true)
        store.replaceFolders(listOf(FavoriteFolderAdded("/sdcard/keep-folder", 1L)))

        val goodMedia = encodeFavoriteMedia(listOf("/sdcard/new.jpg"))
        val badFolders = """{"format":"fossify-gallery-favorite-folders","version":99,"folders":[]}""".toByteArray()
        val zip = buildNamedZip(
            mapOf(
                ENTRY_FAVORITE_MEDIA to goodMedia,
                ENTRY_FAVORITE_FOLDERS to badFolders,
            ),
        )
        val parsed = parseTransferZip(zip)
        assertEquals(setOf(TransferKind.FavoriteMedia), parsed.preview.kinds)
        assertTrue(parsed.entries.containsKey(ENTRY_FAVORITE_FOLDERS))

        val result = runBlocking {
            applyTransferEntries(parsed.entries) { kind, bytes ->
                when (kind) {
                    TransferKind.FavoriteMedia -> store.replaceFiles(decodeFavoriteMedia(bytes))
                    TransferKind.FavoriteFolders -> store.replaceFolders(
                        decodeFavoriteFolders(bytes).map { FavoriteFolderAdded(it.path, it.addedAt) },
                    )
                    else -> Unit
                }
            }
        }
        assertTrue(result is TransferApplyResult.Success)
        val success = result as TransferApplyResult.Success
        assertEquals(setOf(TransferKind.FavoriteMedia), success.applied)
        assertTrue(success.skipped.containsKey(TransferKind.FavoriteFolders))
        val again = FileFavoriteStore(dir)
        assertEquals(setOf("/sdcard/new.jpg"), again.state.value.files)
        assertEquals(setOf("/sdcard/keep-folder"), again.state.value.folders)
    }

    @Test
    fun corruptSingleFileDoesNotApply() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFile("/sdcard/a.jpg", true)
        val result = runBlocking {
            applyTransferEntries(
                mapOf(ENTRY_FAVORITE_MEDIA to "not-a-path\n".toByteArray()),
            ) { _, bytes ->
                store.replaceFiles(decodeFavoriteMedia(bytes))
            }
        }
        assertTrue(result is TransferApplyResult.Failure)
        assertEquals(setOf("/sdcard/a.jpg"), FileFavoriteStore(dir).state.value.files)
    }

    @Test
    fun zipIgnoresUnknownEntriesAndRejectsLegacyDb() {
        val media = encodeFavoriteMedia(listOf("/sdcard/a.jpg"))
        val ok = rawZip(
            mapOf(
                ENTRY_FAVORITE_MEDIA to media,
                "readme.txt" to "hi".toByteArray(),
            ),
        )
        val preview = previewTransfer(ok)
        assertEquals(setOf(TransferKind.FavoriteMedia), preview.kinds)
        assertEquals(1, preview.favoriteMediaCount)

        val poisoned = rawZip(
            mapOf(
                ENTRY_FAVORITE_MEDIA to media,
                LEGACY_DATABASE_NAME to byteArrayOf(1, 2, 3),
            ),
        )
        assertTrue(runCatching { previewTransfer(poisoned) }.isFailure)
    }

    @Test
    fun clearThumbnailCacheStillIndependent() {
        val files = temp.newFolder("files")
        val user = File(files, "userdata").also { it.mkdirs() }
        File(user, "favorites.json").writeText("keep")
        assertEquals(0, clearThumbnailCache(files).removedFiles)
        assertTrue(File(user, "favorites.json").isFile)

        val thumbs = File(files, THUMB_CACHE_DIR_NAME).also { it.mkdirs() }
        File(thumbs, "a.jpg").writeBytes(byteArrayOf(1))
        assertEquals(1, clearThumbnailCache(files).removedFiles)
        assertFalse(thumbs.exists())
        assertEquals("keep", File(user, "favorites.json").readText())
    }

    @Test
    fun diagnosticsZipSkipsLegacyDatabase() {
        val logs = temp.newFolder("logs")
        File(logs, "app.txt").writeText("hello")
        File(logs, LEGACY_DATABASE_NAME).writeBytes(byteArrayOf(7, 7, 7))
        val zip = buildDiagnosticsZip(mapOf("versionName" to "0.1.0"), logs)
        val entries = readZip(zip)
        assertTrue(entries.keys.none { isForbiddenBackupName(it) })
        assertEquals("hello", entries.getValue("logs/app.txt").toString(Charsets.UTF_8))
        assertTrue(entries.getValue("versions.txt").toString(Charsets.UTF_8).contains("versionName=0.1.0"))
        assertTrue(entries.values.none { it.contentEquals(byteArrayOf(7, 7, 7)) })
    }

    @Test
    fun viewerFrameExportRoundTrips() {
        val prefs = ViewerPrefs(
            frameExportConfigured = true,
            frameExportLocation = FrameExportLocation.ChosenFolder,
            frameExportFolder = "/sdcard/Frames",
        )
        val decoded = decodeViewerTransfer(encodeViewerTransfer(prefs))
        assertTrue(decoded.frameExportConfigured)
        assertEquals(FrameExportLocation.ChosenFolder, decoded.frameExportLocation)
        assertEquals("/sdcard/Frames", decoded.frameExportFolder)
    }

    @Test
    fun viewerTransferWithoutFrameExportKeepsTheUnsetDefault() {
        val legacy = """
            {"format":"$FORMAT_SETTINGS_VIEWER","version":$TRANSFER_VERSION,"videoMuted":true}
        """.trimIndent()
        val decoded = decodeViewerTransfer(legacy.toByteArray())
        assertTrue(decoded.videoMuted)
        assertFalse(decoded.frameExportConfigured)
        assertEquals(FrameExportLocation.CurrentFolder, decoded.frameExportLocation)
        assertEquals("", decoded.frameExportFolder)
    }

    @Test
    fun themeStyleRoundTripsAndOldBackupsStayOnM3e() {
        val bytes = encodeAppearanceTransfer(
            AppSettingsFile(themeStyle = org.fossify.gallery.next.userdata.THEME_STYLE_M2),
        )
        val decoded = decodeAppearanceTransfer(bytes)
        assertEquals("m2", decoded.themeStyle)
        val applied = appearanceToAppSettings(decoded, AppSettingsFile())
        assertEquals("m2", applied.themeStyle)

        val legacy = bytes.toString(Charsets.UTF_8).replace(",\"themeStyle\":\"m2\"", "")
        assertFalse(legacy.contains("themeStyle"))
        assertEquals("m3e", decodeAppearanceTransfer(legacy.toByteArray()).themeStyle)

        val corrupt = bytes.toString(Charsets.UTF_8).replace("\"themeStyle\":\"m2\"", "\"themeStyle\":\"material2\"")
        try {
            decodeAppearanceTransfer(corrupt.toByteArray())
            throw AssertionError("invalid themeStyle must be rejected")
        } catch (_: BackupCorruptException) {
        }
    }

    @Test
    fun m2ThemeColorSourceRoundTripsAndOldBackupsUseDefault() {
        val bytes = encodeAppearanceTransfer(
            AppSettingsFile(m2ThemeColorSource = "m2_oxygen_blue"),
        )
        val decoded = decodeAppearanceTransfer(bytes)
        assertEquals("m2_oxygen_blue", decoded.m2ThemeColorSource)
        val applied = appearanceToAppSettings(decoded, AppSettingsFile())
        assertEquals("m2_oxygen_blue", applied.m2ThemeColorSource)

        val legacy = bytes.toString(Charsets.UTF_8).replace(",\"m2ThemeColorSource\":\"m2_oxygen_blue\"", "")
        assertFalse(legacy.contains("m2ThemeColorSource"))
        assertEquals("m2_material_blue", decodeAppearanceTransfer(legacy.toByteArray()).m2ThemeColorSource)

        val corrupt = bytes.toString(Charsets.UTF_8)
            .replace("\"m2ThemeColorSource\":\"m2_oxygen_blue\"", "\"m2ThemeColorSource\":\"strawberry_cream\"")
        try {
            decodeAppearanceTransfer(corrupt.toByteArray())
            throw AssertionError("invalid m2 theme color source must be rejected")
        } catch (_: BackupCorruptException) {
        }
    }

    @Test
    fun fluentThemeStyleAndColorSourceRoundTripAndOldBackupsKeepDefaults() {
        val bytes = encodeAppearanceTransfer(
            AppSettingsFile(
                themeStyle = org.fossify.gallery.next.userdata.THEME_STYLE_FLUENT,
                fluentThemeColorSource = "fluent_purple",
            ),
        )
        val decoded = decodeAppearanceTransfer(bytes)
        assertEquals("fluent", decoded.themeStyle)
        assertEquals("fluent_purple", decoded.fluentThemeColorSource)
        val applied = appearanceToAppSettings(decoded, AppSettingsFile())
        assertEquals("fluent", applied.themeStyle)
        assertEquals("fluent_purple", applied.fluentThemeColorSource)

        val legacy = bytes.toString(Charsets.UTF_8)
            .replace(",\"themeStyle\":\"fluent\"", "")
            .replace(",\"fluentThemeColorSource\":\"fluent_purple\"", "")
        assertFalse(legacy.contains("themeStyle"))
        assertFalse(legacy.contains("fluentThemeColorSource"))
        val restored = decodeAppearanceTransfer(legacy.toByteArray())
        assertEquals("m3e", restored.themeStyle)
        assertEquals("fluent_blue", restored.fluentThemeColorSource)

        val custom = encodeAppearanceTransfer(
            AppSettingsFile(fluentThemeColorSource = "custom"),
        )
        assertEquals("custom", decodeAppearanceTransfer(custom).fluentThemeColorSource)

        val corruptSource = bytes.toString(Charsets.UTF_8)
            .replace("\"fluentThemeColorSource\":\"fluent_purple\"", "\"fluentThemeColorSource\":\"strawberry_cream\"")
        try {
            decodeAppearanceTransfer(corruptSource.toByteArray())
            throw AssertionError("invalid fluent theme color source must be rejected")
        } catch (_: BackupCorruptException) {
        }
        val corruptMonet = bytes.toString(Charsets.UTF_8)
            .replace("\"fluentThemeColorSource\":\"fluent_purple\"", "\"fluentThemeColorSource\":\"monet\"")
        try {
            decodeAppearanceTransfer(corruptMonet.toByteArray())
            throw AssertionError("monet is not a Fluent color source")
        } catch (_: BackupCorruptException) {
        }
    }

    @Test
    fun scanBarRoundTripsWithAppearanceAndOldBackupsStayOn() {
        val off = encodeAppearanceTransfer(AppSettingsFile(showScanBar = false, diagnosticsEnabled = false))
        val decoded = decodeAppearanceTransfer(off)
        assertFalse(decoded.showScanBar)
        val applied = appearanceToAppSettings(
            decoded,
            AppSettingsFile(showScanBar = true, diagnosticsEnabled = false),
        )
        assertFalse(applied.showScanBar)
        assertFalse(applied.diagnosticsEnabled)

        val legacy = off.toString(Charsets.UTF_8).replace(",\"showScanBar\":false", "")
        assertFalse(legacy.contains("showScanBar"))
        val restored = appearanceToAppSettings(
            decodeAppearanceTransfer(legacy.toByteArray()),
            AppSettingsFile(showScanBar = false),
        )
        assertTrue(restored.showScanBar)
    }

    @Test
    fun floatingBottomBarRoundTripsWithAppearanceAndOldBackupsStayOn() {
        val off = encodeAppearanceTransfer(AppSettingsFile(floatingBottomBar = false))
        val decoded = decodeAppearanceTransfer(off)
        assertFalse(decoded.floatingBottomBar)
        assertTrue(decoded.fluentFloatingBottomBar)
        val applied = appearanceToAppSettings(
            decoded,
            AppSettingsFile(floatingBottomBar = true),
        )
        assertFalse(applied.floatingBottomBar)
        assertTrue(applied.fluentFloatingBottomBar)

        val legacy = off.toString(Charsets.UTF_8).replace(",\"floatingBottomBar\":false", "")
        assertFalse(legacy.contains("floatingBottomBar"))
        val restored = appearanceToAppSettings(
            decodeAppearanceTransfer(legacy.toByteArray()),
            AppSettingsFile(floatingBottomBar = false),
        )
        assertTrue(restored.floatingBottomBar)
        assertTrue(restored.fluentFloatingBottomBar)
    }

    @Test
    fun fluentFloatingBottomBarExportsAndRestoresIndependently() {
        val bytes = encodeAppearanceTransfer(
            AppSettingsFile(
                floatingBottomBar = true,
                fluentFloatingBottomBar = false,
            ),
        )
        val text = bytes.toString(Charsets.UTF_8)
        assertTrue(text.contains("\"floatingBottomBar\":true"))
        assertTrue(text.contains("\"fluentFloatingBottomBar\":false"))
        val decoded = decodeAppearanceTransfer(bytes)
        assertTrue(decoded.floatingBottomBar)
        assertFalse(decoded.fluentFloatingBottomBar)
        val applied = appearanceToAppSettings(decoded, AppSettingsFile())
        assertTrue(applied.floatingBottomBar)
        assertFalse(applied.fluentFloatingBottomBar)

        val legacy = text.replace(",\"fluentFloatingBottomBar\":false", "")
        assertFalse(legacy.contains("fluentFloatingBottomBar"))
        assertTrue(decodeAppearanceTransfer(legacy.toByteArray()).fluentFloatingBottomBar)
    }

    @Test
    fun customAccentHexRoundTripsPerSkinAndOldBackupsUseDefaults() {
        val bytes = encodeAppearanceTransfer(
            AppSettingsFile(
                customAccentHex = "#AA1122",
                m2CustomAccentHex = "#22BB33",
                fluentCustomAccentHex = "#0F6CBD",
            ),
        )
        val decoded = decodeAppearanceTransfer(bytes)
        assertEquals("#AA1122", decoded.customAccentHex)
        assertEquals("#22BB33", decoded.m2CustomAccentHex)
        assertEquals("#0F6CBD", decoded.fluentCustomAccentHex)
        val applied = appearanceToAppSettings(decoded, AppSettingsFile())
        assertEquals("#AA1122", applied.customAccentHex)
        assertEquals("#22BB33", applied.m2CustomAccentHex)
        assertEquals("#0F6CBD", applied.fluentCustomAccentHex)

        val legacy = bytes.toString(Charsets.UTF_8)
            .replace(",\"m2CustomAccentHex\":\"#22BB33\"", "")
            .replace(",\"fluentCustomAccentHex\":\"#0F6CBD\"", "")
        assertFalse(legacy.contains("m2CustomAccentHex"))
        assertFalse(legacy.contains("fluentCustomAccentHex"))
        val restored = decodeAppearanceTransfer(legacy.toByteArray())
        assertEquals(org.fossify.gallery.next.userdata.THEME_ACCENT_DEFAULT, restored.m2CustomAccentHex)
        assertEquals(org.fossify.gallery.next.userdata.THEME_ACCENT_DEFAULT, restored.fluentCustomAccentHex)
        assertEquals("#AA1122", restored.customAccentHex)

        listOf(
            "\"m2CustomAccentHex\":\"#22BB33\"" to "\"m2CustomAccentHex\":\"nope\"",
            "\"fluentCustomAccentHex\":\"#0F6CBD\"" to "\"fluentCustomAccentHex\":\"nope\"",
        ).forEach { (from, to) ->
            val corrupt = bytes.toString(Charsets.UTF_8).replace(from, to)
            try {
                decodeAppearanceTransfer(corrupt.toByteArray())
                throw AssertionError("invalid per-skin accent must be rejected: $to")
            } catch (_: BackupCorruptException) {
            }
        }
    }

    @Test
    fun oldBrowseFileLeavesLayoutUnset() {
        val json = """
            {"format":"fossify-gallery-settings-browse","version":1,"navSlots":["Albums","Photos"],"albumSort":"Name","albumSortDescending":false}
        """.trimIndent()
        val decoded = decodeBrowseTransfer(json.toByteArray())
        assertEquals(listOf(HomeNavSlot.Albums, HomeNavSlot.Photos), browseNavSlots(decoded))
        assertNull(decoded.layout)
        assertNull(decoded.columnsPortrait)
        assertNull(decoded.columnsLandscape)
        assertNull(decoded.randomSeed)
    }

    @Test
    fun oldContentSortFileDoesNotIncludeView() {
        val json = """
            {"format":"fossify-gallery-settings-content-sort","version":1,"locations":[{"key":"__all__","sort":"Name","sortDescending":false}]}
        """.trimIndent()
        val decoded = decodeContentSortTransfer(json.toByteArray())
        assertFalse(decoded.includesView)
        assertNull(decoded.locations.single().layout)
        assertNull(decoded.locations.single().shortcuts)
    }

    @Test
    fun newCategoriesRoundTripInsideTheZip() {
        val snapshot = TransferSnapshot(
            navSlots = DEFAULT_NAV_SLOTS,
            albumLayout = AlbumLayout.List,
            albumColumnsPortrait = 4,
            albumColumnsLandscape = 6,
            albumRandomSeed = 42L,
            contentSort = listOf(
                ContentSortLocation(
                    key = "__all__",
                    sort = "DateTaken",
                    sortDescending = true,
                    group = "Day",
                    showCount = false,
                    layout = "List",
                    columnsPortrait = 2,
                    columnsLandscape = 4,
                    showFileName = true,
                    filter = listOf("Video"),
                    shortcuts = listOf("Share", "Delete"),
                    randomSeed = 7L,
                ),
            ),
            favoriteFolderView = FavoriteFolderPrefs(
                layout = AlbumLayout.List,
                columnsPortrait = 2,
                columnsLandscape = 6,
            ),
            folderState = folderStateFromStore(
                FolderUserState(
                    folders = mapOf(
                        "/sdcard/DCIM" to FolderUserRecord(pinned = true, customOrder = 0),
                        "/sdcard/Camera" to FolderUserRecord(pinned = false, customOrder = 1),
                    ),
                    hiddenPaths = setOf("/sdcard/Secret"),
                    excludedPrefixes = listOf("/sdcard/Android"),
                ),
            ),
            photoConfigs = listOf(
                PhotoConfig(
                    id = "cfg-1",
                    name = "Trip",
                    sources = listOf(
                        PhotoSource(kind = PhotoSourceKind.Folder, path = "/sdcard/DCIM", protected = true),
                    ),
                ),
            ),
            photoConfigLastOpenedId = "cfg-1",
        )
        val entries = readZip(buildTransferZip(snapshot))
        val browse = decodeBrowseTransfer(entries.getValue(ENTRY_SETTINGS_BROWSE))
        assertEquals("List", browse.layout)
        assertEquals(4, browse.columnsPortrait)
        assertEquals(42L, browse.randomSeed)
        val content = decodeContentSortTransfer(entries.getValue(ENTRY_SETTINGS_CONTENT_SORT))
        assertTrue(content.includesView)
        assertEquals("Day", content.locations.single().group)
        assertEquals(listOf("Share", "Delete"), content.locations.single().shortcuts)
        val view = decodeFavoriteFolderView(entries.getValue(ENTRY_FAVORITE_FOLDER_VIEW))
        assertEquals(AlbumLayout.List, view.layout)
        assertEquals(2, view.columnsPortrait)
        val folders = decodeFolderState(entries.getValue(ENTRY_FOLDER_STATE))
        assertEquals(listOf("/sdcard/DCIM", "/sdcard/Camera"), folders.order)
        assertEquals(listOf("/sdcard/DCIM"), folders.pinned)
        assertEquals(listOf("/sdcard/Secret"), folders.hidden)
        val configs = decodePhotoConfigs(entries.getValue(ENTRY_PHOTO_CONFIGS))
        assertEquals("cfg-1", configs.lastOpenedId)
        assertEquals("/sdcard/DCIM", configs.configs.single().sources.single().path)
        assertTrue(configs.configs.single().sources.single().protected)
    }

    @Test
    fun unreadableKindStaysListedAndCanBeLeftOut() {
        val zip = rawZip(
            mapOf(
                ENTRY_FAVORITE_MEDIA to encodeFavoriteMedia(listOf("/sdcard/a.jpg")),
                ENTRY_FOLDER_STATE to """{"format":"nope"}""".toByteArray(),
            ),
        )
        val parsed = parseTransferBytes(zip)
        assertEquals(setOf(TransferKind.FavoriteMedia), parsed.preview.kinds)
        assertEquals(setOf(TransferKind.FolderState), parsed.preview.unreadable)
        assertEquals(
            setOf(ENTRY_FAVORITE_MEDIA),
            parsed.selecting(setOf(TransferKind.FavoriteMedia)).keys,
        )
    }

    private fun readZip(bytes: ByteArray): Map<String, ByteArray> {
        val scratch = File.createTempFile("xfer", ".zip", temp.root)
        scratch.writeBytes(bytes)
        return ZipFile(scratch).use { zip ->
            val out = linkedMapOf<String, ByteArray>()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                out[entry.name] = zip.getInputStream(entry).use { it.readBytes() }
            }
            out
        }
    }

    private fun rawZip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
