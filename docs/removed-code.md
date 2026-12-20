# 已删除功能的代码残留

界面已经拿掉、实现还留在 `next/` 里的功能。先不删这些代码。

产品上不要加回来的名单在 `AGENT.md`。这份文件只记代码位置。存储键和备份字段按 `AGENT.md` 第 2 节第 6 条保留，不要改名。

下面每一节先写界面现在的行为，再写还在的代码。标了「先留」的是旧数据还能读回来所依赖的部分。

## 内容分组：类型、扩展名、文件夹、直接子文件夹

分组菜单只有不分组、日、月、年，对应 `ContentGroupGranularity`。按类型、按扩展名、按文件夹、按直接子文件夹分组已经不在界面上。

旧偏好仍要能读。`parseContentGroupGranularity` 把这些旧名字折成现在的枚举，缺省仍是按日：

| 磁盘上的旧值 | 读成 |
| --- | --- |
| `ModifiedDay`、`TakenDay` | 日 |
| `ModifiedMonth`、`TakenMonth` | 月 |
| `Type`、`Extension`、`Folder`、`DirectSubfolder` | 不分组 |

位置：`next/src/main/java/org/fossify/gallery/next/browse/ContentBrowse.kt` 的 `parseContentGroupGranularity`。调用方是 `next/src/main/java/org/fossify/gallery/next/userdata/ContentViewPreferences.kt`。这一段先留。

分组计算本身还在，生产路径不会走到：

| 符号 | 位置 |
| --- | --- |
| `directSubfolderKey` | `browse/ContentBrowse.kt` |
| `allContentDirectSubfolder` | 同上，只被 `directSubfolderKey` 调用 |
| `directSubfolderBucketsUnderFolder`、`allContentDirectSubfolderUsesVolumeFirstLevel` | `next/src/test/java/org/fossify/gallery/next/browse/ContentBrowseTest.kt` |
| `searchContentKeyIsSyntheticForPrefsAndGrouping` 里对 `directSubfolderKey` 的断言 | `next/src/test/java/org/fossify/gallery/next/browse/SearchMediaTest.kt` |

`browseContent` 不调用这两个函数。

## 第二套加载优先级

扫描只有一条路径：`scanIndex`。`speed`（只读 MediaStore）和 `accuracy`（文件系统字段覆盖 MediaStore）会改变扫描结果，没有单独实现。任何存下来的字符串都读成 `Phase2`。

| 符号 | 位置 | 现在做什么 |
| --- | --- | --- |
| `LoadPriority`、`loadPriorityFromStored`、`scanForLoadPriority` | `next/src/main/java/org/fossify/gallery/next/backup/LoadPriority.kt` | 枚举只有 `Phase2`。`scanForLoadPriority` 检查后调用 `scanIndex` |
| `LOAD_PRIORITY_PHASE2`（`"phase2"`） | `userdata/AppSettingsStore.kt` | 唯一写出的值 |
| `AppSettingsFile.loadPriority` | 同上 | `app_settings.json` 的字段。`normalized()` 每次都写成 `phase2` |
| 扫描入口 | `GalleryRuntime.kt` 构造 `DefaultMediaRepository` 时 | 读出 `loadPriority`，再交给 `scanForLoadPriority` |
| `appearanceToAppSettings` | `backup/SettingsTransfer.kt` | 外观导入时把原来的 `loadPriority` 抄回去，随后 `normalized()` 仍写成 `phase2` |
| `LoadPriorityTest` | `next/src/test/java/org/fossify/gallery/next/backup/LoadPriorityTest.kt` | `speed` 和 `accuracy` 与 `scanIndex` 结果相同 |
| `AppSettingsTest` 里 `loadPriority` 为 `"speed"` 的用例 | `next/src/test/java/org/fossify/gallery/next/userdata/AppSettingsTest.kt` | 读回后是 `phase2` |

`loadPriority` 这个 JSON 字段先留。包装函数可以以后收成直接调用 `scanIndex`，字段名不要改。

## 查看器背景的旧键

全屏背景现在存在 `app_settings.json` 的 `mediaBackground`。以前只作用于视频，键是查看器 DataStore 的 `video_background`。设置页不再写这个旧键。

还在的读路径：进程启动时，如果 `mediaBackground` 仍是空的，读一次旧键并写入新字段。用户之后改成「跟随主题」不会被再迁移一次。

| 符号 | 位置 |
| --- | --- |
| `ViewerPrefs.videoBackground` | `userdata/ViewerPreferences.kt`。`update()` 不写它 |
| `KEY_VIDEO_BACKGROUND`（`"video_background"`） | 同上 |
| `Preferences.toViewerPrefs` | 同上，只读 |
| `seedMediaBackgroundFromViewer` | `GalleryRuntime.kt` |
| `adoptLegacyMediaBackground`、`MEDIA_BACKGROUND_UNSET` | `userdata/MediaBackground.kt` |
| `ViewerPreferencesTest` | `next/src/test/java/org/fossify/gallery/next/userdata/ViewerPreferencesTest.kt` |
| `MediaBackgroundTest` | `next/src/test/java/org/fossify/gallery/next/userdata/MediaBackgroundTest.kt` |

旧键先留，否则只存过 `video_background` 的安装会丢掉当时的背景选择。

## 动态「相机」快捷方式

创建动态快捷方式的代码已经不在。冷启动仍会清掉本应用的全部动态快捷方式，避免旧安装的桌面入口还在。

| 符号 | 位置 |
| --- | --- |
| `clearDynamicShortcuts` | `NextActivity.kt`，`onCreate` 里调用 |

钉到主屏幕是另一件事，还在用：`files/PinShortcut.kt` 的 `requestPinMediaShortcut`，选择菜单里的 `ContentShortcutAction.Shortcut`。不要把它和动态「相机」快捷方式一起清掉。

系统相机把刚拍的文件交回来看，也还在用：`system/SystemIntents.kt` 的 `SystemIntentKind.CameraReview`，`NextActivity.applyIncomingIntent` 按单个文件打开。这不是「打开系统相机」。

## 配置快捷操作

“配置快捷操作”弹窗、视图菜单入口以及保存/恢复回调已经移除。内容网格保存的 `shortcuts` 偏好和备份字段暂时保留，避免旧备份和已有 DataStore 数据读不回来。

| 符号 | 位置 |
| --- | --- |
| `ContentViewPreferences.setShortcuts`、`resetShortcuts`、`shortcuts` | `userdata/ContentViewPreferences.kt` |
| `parseContentShortcuts`、`encodeContentShortcuts`、`sanitizeContentShortcutsForSave`、`effectiveContentShortcuts` | `browse/ContentShortcuts.kt` |
| `SettingsTransfer` / `ContentSortTransferIO` 的 shortcuts 字段 | `backup/` |

## 合并时的空参数

`extraIncludedFolders` 没有界面，也不改变合并结果。参数上标了未使用。

| 符号 | 位置 |
| --- | --- |
| `mergeMediaSources` 的 `extraIncludedFolders` | `files/IndexMerge.kt` |
| `buildIndexSnapshot` 的同名参数 | 同上，原样传给 `mergeMediaSources` |

## 已核对、没有实现残留

这些在产品名单里，源码里没有功能实现：

| 功能 | 现在的代码 |
| --- | --- |
| 幻灯片 | 没有幻灯片类型、画面或偏好 |
| 编辑器滤镜 | `ui/editor/ImageEditorViewModel.kt` 的 `EditorTool` 只有 `Crop` 和 `Draw`。`ui/editor/ImageEditorScreen.kt` 的工具选择只放这两项 |
| 自选封面 | `index/FolderAggregate.kt` 的封面临时取该文件夹 `modifiedAt` 最新的媒体。没有封面覆盖字段 |
| 打开系统相机 | 没有拉起系统相机的入口 |
