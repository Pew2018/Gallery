# 项目文件清单

本文件列出 `next/` 模块和仓库根目录的工程文件（不含 `.gradle/`、`build/` 等生成物）。新增、删除、重命名源文件或资源时同步这里。文件用途以文件头注释和 `docs/project.md` 为准。

## 1. 仓库根目录

| 路径 | 用途 |
| --- | --- |
| `AGENT.md` | 仓库工作规则（范围、代码规则、构建、文案、文档） |
| `README.md` | 面向用户的英文说明，不写工程细节 |
| `LICENSE` | GPL-3.0 |
| `docs/project.md` | 当前行为、分层、运行时、存储、构建 |
| `docs/removed-code.md` | 已下线功能仍留在代码里的位置 |
| `docs/file-inventory.md` | 本文件 |
| `docs/ui-inventory.md` | UI 屏幕、弹层、组件清单 |
| `docs/skin-inventory.md` | 三套皮肤的配色、字体、动效与分叉位置 |
| `docs/widget-wrapper-matrix.md` | 业务屏幕使用的包装组件与三套皮肤映射 |
| `docs/adding-a-skin.md` | 新增 UI 皮肤的完整指导 |
| `gradle.properties` | `APP_ID`、`VERSION_CODE`、`VERSION_NAME`、Gradle 堆内存 |
| `settings.gradle.kts` / `build.gradle.kts` | 工程与模块配置 |
| `gradle/` | Gradle wrapper 与版本目录 |
| `buildSrc/` | 构建约定插件与依赖管理 |
| `gradlew` / `gradlew.bat` | Gradle wrapper 入口 |
| `tools/i18n/` | `translations.tsv`（唯一文案源）+ `build.py`（生成各语言 `strings.xml`） |
| `.github/workflows/rewrite.yml` | CI：构建与测试 `:next`，arm64 release |

## 2. `next/src/main/java/org/fossify/gallery/next/` 顶层（进程入口与 Activity）

| 文件 | 用途 |
| --- | --- |
| `NextActivity.kt` | 主入口：相册首页、权限申请、外部 `MAIN/VIEW/PICK` 分发、冷启动 `clearDynamicShortcuts` |
| `FolderActivity.kt` | 单个文件夹（或 `All`/`Favorites`/照片集）作为独立窗口打开 |
| `SearchActivity.kt` | 全局搜索独立窗口 |
| `SettingsActivity.kt` | 设置各页作为独立 Activity 的宿主与状态 |
| `FolderPickerActivity.kt` | 全屏文件夹/文件选择器（复制、移动目标） |
| `EditorActivity.kt` | 图片编辑独立窗口 |
| `PhotoConfigsActivity.kt` | 照片配置列表 |
| `PhotoConfigEditorActivity.kt` | 新建或编辑一条照片配置 |
| `PhotoConfigActivityResult.kt` | 照片配置编辑页回传结果的小工具 |
| `StandaloneLibraryActivity.kt` | 单个库页作为独立窗口打开 |
| `HierarchicalLaunch.kt` | 统一启动页面、选择是否带转场动画 |
| `GalleryRuntime.kt` | 进程内唯一索引与用户表：构造 `DefaultMediaRepository`、迁移旧键、维护小部件 |
| `ShellInfo.kt` | 壳层标识信息 |

## 3. 非 UI 包

### `access/`

| 文件 | 用途 |
| --- | --- |
| `AccessModel.kt` | 把系统授权事实映射成 `AccessSnapshot`；`None`/`Partial`/`Media`/`AllFiles` |
| `AndroidAccessReader.kt` | 读取授权状态、拉起系统所有文件访问页面 |

### `index/`

| 文件 | 用途 |
| --- | --- |
| `MediaModels.kt` | `MediaItem`、`Folder`、`IndexSnapshot` 等模型 |
| `MediaRepository.kt` | 快照订阅接口：`refresh()`、`applyChange`、变更叠加速口 |
| `DefaultMediaRepository.kt` | 唯一扫描实现：单飞、代次、冷启动缓存、媒体库通知叠加 |
| `IndexScanner.kt` | 扫描实现（只从 `DefaultMediaRepository` 调用） |
| `SnapshotCache.kt` | 上一份完整快照的 JSON 缓存读写 |
| `CaptureMerge.kt` | MediaStore 新到行在扫描确认前临时叠到快照上 |
| `FolderAggregate.kt` | 文件夹聚合与自动封面（`modifiedAt` 最新的媒体） |
| `PathRules.kt` | 路径规范化与主键规则纯函数 |

### `media/`

| 文件 | 用途 |
| --- | --- |
| `AndroidMediaStoreQuery.kt` | MediaStore 查询与投影 |
| `MediaStoreSource.kt` | 只读 MediaStore 构建快照行（`Media` 授权） |
| `MediaStoreQuery.kt` | 查询接口 |
| `MediaStoreChangeQuery.kt` | 针对新增行的增量查询 |
| `ExternalMediaNotice.kt` | 合并媒体库变更通知 |
| `MimeKind.kt` | mime → `MediaKind` |
| `PortraitRules.kt` | 旧版人像`sdcard/img*` 目录识别规则 |

### `files/`

| 文件 | 用途 |
| --- | --- |
| `FileSystemSource.kt` | `AllFiles` 授权下的文件系统遍历（含 `.nomedia`、扩展名白名单） |
| `ExtensionWhitelist.kt` | 文件系统来源的扩展名白名单 |
| `StorageRoots.kt` | 存储根目录列表 |
| `IndexMerge.kt` | MediaStore 与文件系统按规范化路径合并 |
| `MediaChange.kt` | 写操作唯一入口：复制、移动、重命名、隐藏、删除、回收站恢复等 |
| `MediaIntents.kt` | 分享/打开等 Intent 构造 |
| `RecycleBin.kt` | 回收站目录映射与恢复/清空/永久删除 |
| `ConflictPolicy.kt` | 重名策略：重命名、跳过、覆盖 |
| `DestinationCheck.kt` | 目标目录校验，不自动 `mkdirs` |
| `StillEdit.kt` | 静态图片旋转/翻转后的像素方向变换 |
| `AndroidImageFileEditor.kt` | 写入编辑后的图片文件 |
| `PinShortcut.kt` | 请求启动器固定快捷方式（保留功能） |
| `ExifDates.kt` | EXIF 时间读写辅助 |
| `MediaStoreDates.kt` | 向 MediaStore 写入拍摄时间 |
| `VideoFrameExport.kt` | 视频帧导出为 JPEG |
| `VideoFrameIndex.kt` | 视频采样时间戳索引（逐帧导出用） |

### `browse/`

| 文件 | 用途 |
| --- | --- |
| `AlbumSort.kt` | 相册排序与自然比较 |
| `ContentBrowse.kt` | 内容排序、筛选、分组、搜索纯函数 |
| `ContentShortcuts.kt` | 旧快捷操作偏好解析（界面已移除，见 `docs/removed-code.md`） |
| `FolderHidden.kt` | 隐藏路径判定 |
| `FolderProperties.kt` | 文件夹属性计算（数量、封面等） |
| `GlobalSearch.kt` | 内存库搜索：相册/路径/文件名、多词 AND、筛选排序 |
| `GridChrome.kt` | 网格滚动时日期条显隐阈值等几何计算 |
| `NavSlots.kt` | 底栏 2–4 个槽位的顺序与校验 |
| `PhotoConfigResolve.kt` | 照片配置来源解析与锁保护 |
| `SearchMedia.kt` | 页面显示名子串匹配 |
| `SelectionActions.kt` | 选区可用操作与分组 |
| `SelectionGesture.kt` | 拖动选择手势状态 |
| `SelectionModel.kt` | 选区集合模型 |
| `SelectionSummary.kt` | 选区计数与摘要 |
| `SortDirection.kt` | 排序菜单持久化结果 |
| `BatchRename.kt` | 批量重命名：同一基础名生成不冲突的新名称 |

### `editor/`

| 文件 | 用途 |
| --- | --- |
| `EditorBitmapOps.kt` | 裁剪、旋转、翻转、改尺寸、绘制、马赛克、模糊等位图操作 |
| `EditorSave.kt` | 保存到同目录/另存/替换原图 |
| `ExifPreserve.kt` | 编辑后 EXIF 保留与方向写回 |
| `BrushColors.kt` | 画笔 HSV 颜色模型与预设色 |
| `FlatSliderMath.kt` | 扁平滑块几何与淡出纯函数 |

### `userdata/`

| 文件 | 用途 |
| --- | --- |
| `AppSettingsStore.kt` | `filesDir/userdata/app_settings.json` 全部应用设置 |
| `ContentViewPreferences.kt` | 内容网格按键的排序、分组、布局、列数、过滤、旧 shortcuts |
| `AlbumHomePreferences.kt` | 相册首页布局、列数、排序 |
| `FolderUserStore.kt` | 置顶、自定义顺序、隐藏、排除 |
| `FavoriteStore.kt` | 收藏的媒体与相册/文件夹 |
| `FavoriteFolderPreferences.kt` | 收藏相册页属性 |
| `PhotoConfigStore.kt` | 照片配置（名称 + 来源 + 保护标记） |
| `ViewerPreferences.kt` | 查看器 DataStore 偏好与旧 `video_background` 键 |
| `MediaBackground.kt` | 全屏背景新字段与旧键迁移 |
| `FileSearchHistoryStore.kt` | 页面搜索最近 8 条历史 |

### `security/`

| 文件 | 用途 |
| --- | --- |
| `LockModels.kt` | `LockKind`、`LockConfig`、`LockMethod`、`BackupMethod` 与校验 |
| `LockStore.kt` | 锁配置 JSON 存储（兼容 schema 1/2） |
| `UnlockSession.kt` | 进程内解锁时间戳（不落盘） |
| `UnlockThrottle.kt` | 失败尝试限流 |
| `BiometricAuthenticator.kt` | 系统生物识别提示，负面按钮即备份 PIN/图案 |
| `BiometricStop.kt` | 识别错误码 |
| `SecurityViewModel.kt` | 设置页安全状态宿主 |

### `system/`

| 文件 | 用途 |
| --- | --- |
| `SystemIntents.kt` | 外部 `VIEW`/`PICK`/`EDIT`/`CROP`/壁纸等意图解析 |
| `ContentPathResolver.kt` | 传入 URI → 规范化绝对路径 |
| `FolderWidget.kt` | 桌面文件夹小部件渲染 |
| `FolderWidgetProvider.kt` | 小部件提供者与配置 |
| `DebugStrictMode.kt` | debug 构建 StrictMode |

### `viewer/`

| 文件 | 用途 |
| --- | --- |
| `ViewerSession.kt` | 查看器会话：id 顺序、当前页、来源 |
| `ViewerViewModel.kt` | 查看器状态与预取 |
| `ViewerDecode.kt` | 图片/视频解码 |
| `ViewerGesture.kt`、`ViewerPinch.kt`、`ViewerFling.kt` | 手势状态机、捏合、惯性 |
| `PanClamp.kt`、`OneToOneScale.kt`、`ViewerWindow.kt` | 平移夹紧、1:1 缩放、可视窗口 |
| `ViewerPose.kt`、`ViewerSettle.kt` | 页面姿态与回弹 |
| `MediaDetails.kt` | 详情字段 |
| `VideoZoom.kt`、`VideoFrames.kt`、`VideoPlaybackControls.kt` | 视频缩放、逐帧索引、播放控件状态 |
| `EditorEnter.kt` | 从查看器进入编辑器的入场状态 |

### `backup/`

| 文件 | 用途 |
| --- | --- |
| `UserTransfer.kt` | 按类别导入导出总控、坏文件跳过、坏条目不影响其他条目 |
| `SettingsTransfer.kt` | 外观/浏览/内容排序/查看器/诊断设置 JSON 互转 |
| `ContentSortTransferIO.kt` | 内容排序传输字段 |
| `FavoriteMediaTransfer.kt` | `favorite-media.txt` |
| `FavoriteFoldersTransfer.kt`、`FavoriteFolderViewTransfer.kt` | 收藏相册 JSON |
| `FolderStateTransfer.kt` | 置顶、隐藏、排除 JSON |
| `PhotoConfigTransfer.kt` | 照片配置 JSON |
| `PreferenceDump.kt` | 设置快照转储 |
| `DiagnosticsZip.kt` | 诊断日志打包 |
| `BackupZip.kt` | 备份 zip 容器 |
| `BackupNames.kt`、`TransferNames.kt`、`BackupPayload.kt`、`BackupRestore.kt` | 文件名、格式载荷与旧版占位 |
| `LoadPriority.kt` | 旧加载优先级字段兼容（只剩 `Phase2`） |
| `ThumbnailCache.kt` | 缓存上限字段传输辅助 |
| `AppLanguage.kt` | 语言包装 `wrapAppLanguage` |

## 4. `next/src/main/java/org/fossify/gallery/next/ui/` 清单

> 屏幕、弹层与包装组件的职责、皮肤分叉见 `docs/ui-inventory.md`、`docs/widget-wrapper-matrix.md` 和 `docs/skin-inventory.md`，这里只做文件索引。

### 4.1 页面与导航

`AccessHome.kt`、`ContentGridScreen.kt`、`FavoritesHome.kt`、`FolderListHome.kt`、`GalleryLibrary.kt`、`SearchScreen.kt`、`ViewerScreen.kt`、`PhotoConfigsHome.kt`、`PhotoConfigEditor.kt`、`UnlockScreens.kt`、`SystemScreens.kt`、`SettingsScreen.kt`、`SecurityScreens.kt`、`AppearancePages.kt`、`GalleryBackNav.kt`、`GalleryDestination.kt`、`GalleryChrome.kt`、`LibraryLaunch.kt`、`LibrarySession.kt`、`NavSlotLabels.kt`、`ShellMotion.kt`、`PredictiveBackDismiss.kt`、`ViewerLanding.kt`、`EditorEnterOverlay.kt`、`MediaBackdrop.kt`、`FlightClock.kt`

### 4.2 包装层（皮肤分叉只允许出现在这里及 `4.1` 中已有分叉的页面）

`AppControls.kt`、`AppInputs.kt`、`AppFeedback.kt`、`AppSheet.kt`、`AppAlertDialog.kt`、`ExpressiveMenus.kt`、`M2Components.kt`、`M2ClassicSwitch.kt`、`M2WheelPicker.kt`、`Material2Skin.kt`、`Material2Palette.kt`、`Material2Motion.kt`、`SystemBars.kt`、`NextTheme.kt`、`SelectionTopBar.kt`、`PhotosTooltip.kt`、`TooltipMotion.kt`、`FontTier.kt`、`ImeDismiss.kt`、`FluentSkin.kt`、`FluentPalette.kt`、`FluentComponents.kt`、`settings/SettingsComponents.kt`、`settings/ThemeManager.kt`、`settings/ThemeColorUtils.kt`、`settings/M2ThemePresets.kt`、`settings/FluentThemePresets.kt`、`sort` 相关 `SortMenus.kt`

### 4.3 弹层与对话框

`AppSheet.kt`、`AppAlertDialog.kt`、`ConflictSheet.kt`、`ContentDisplayDialog.kt`、`FixTakenAtDialog.kt`、`ResizeDialog.kt`、`SearchFilterDialog.kt`、`UnlockFlow.kt`、`BrushColorSheet.kt`（编辑）、`VideoPlaybackBar.kt`

### 4.4 网格、缩略图、选择

`CoverThumbnail.kt`、`VideoThumbnailDiskCache.kt`、`SelectionThumb.kt`、`SelectionDragModifier.kt`、`SelectionSaver.kt`、`SelectionTopBar.kt`、`CellBoundsStore.kt`、`EphemeralLazyState.kt`、`PriorityGate.kt`、`PickerContract.kt`、`PickerState.kt`、`MediaBackdrop.kt`

### 4.5 编辑器

`ui/editor/ImageEditorScreen.kt`、`ui/editor/ImageEditorViewModel.kt`、`ui/editor/BrushColorSheet.kt`、`ui/editor/FlatSlider.kt`

### 4.6 设置子包

`ui/settings/ThemeManager.kt`、`ui/settings/ThemeColorUtils.kt`、`ui/settings/M2ThemePresets.kt`、`ui/settings/FluentThemePresets.kt`、`ui/settings/SettingsComponents.kt`、`ui/settings/AppearancePages.kt`

### 4.7 其他工具文件

`EphemeralLazyState.kt`、`PriorityGate.kt`、`UserDateFormat.kt`、`AccessHome.kt`（权限说明页）、`SortMenus.kt`、`NavSlotLabels.kt`、`FontTier.kt`、`ShellMotion.kt`、`TooltipMotion.kt`、`ImeDismiss.kt`、`FlightClock.kt`、`CellBoundsStore.kt`、`SelectionSaver.kt`、`PickerState.kt`、`PickerContract.kt`、`GalleryBackNav.kt`、`GalleryDestination.kt`、`LibraryLaunch.kt`、`LibrarySession.kt`

## 5. `next/src/main/res/`

| 路径 | 内容 |
| --- | --- |
| `values/arrays.xml` | 语言列表、深色模式选项等数组 |
| `values/colors.xml`、`values-night/colors.xml` | 平台主题色（状态栏/窗口底） |
| `values/themes.xml`、`values-night/themes.xml` | 平台主题、Activity 转场 |
| `values/attrs.xml` | 自定义属性 |
| `values/strings.xml` + `values-{ar,az,bn,bqi-rIR,en,fa,ru,vi,zh-rTW}/strings.xml` | 10 种语言字符串（由 `tools/i18n/build.py` 生成，勿手改） |
| `values/strings.xml` 为默认 | 简体中文；另设 `values-en` 等 |
| `anim/m3e_activity_enter.xml`、`m3e_activity_exit.xml` | M3E Activity 转场 |
| `drawable/ic_launcher_*.xml`、`mipmap-anydpi-v26/mipmap-anydpi-v33` | 启动图标 |
| `drawable/ic_scan_frame.xml` | 扫描示意框 |
| `drawable/photos_ic_*.xml`、`photos_edit_symbols_20dp.xml` | 编辑器与筛选图标 |
| `layout/viewer_player_view.xml`、`layout/widget_folder.xml` | 视频播放容器、桌面小部件 |
| `xml/file_paths.xml`、`xml/folder_widget_info.xml`、`xml/locales_config.xml` | FileProvider、小部件元数据、语言配置 |

## 6. `next/src/test/java/org/fossify/gallery/next/` 测试清单

单元测试只放 JVM，不碰 Android 框架（见 `AGENT.md` 第 3 节）。

| 包 | 文件 |
| --- | --- |
| 根 | `ShellInfoTest` |
| `access` | `MapAccessTest` |
| `backup` | `LoadPriorityTest`、`ThumbnailCacheLimitTransferTest`、`UserTransferTest` |
| `browse` | `AlbumSortTest`、`ContentBrowseTest`、`ContentShortcutsTest`、`FavoriteFolderAlbumsTest`、`FolderHiddenTest`、`FolderPropertiesTest`、`GlobalSearchTest`、`GridChromeTest`、`NavSlotsTest`、`PhotoConfigResolveTest`、`SearchMediaTest`、`SelectionActionsTest`、`SelectionGestureTest`、`SelectionModelTest`、`SortDirectionTest` |
| `editor` | `BrushColorsTest`、`CropDragTest`、`EditorBitmapOpsTest`、`ExifPreserveTest`、`FlatSliderMathTest` |
| `files` | `AndroidImageFileEditorTest`、`DestinationCheckTest`、`ExifDatesTest`、`FileSystemSourceTest`、`FixTakenAtTest`、`IndexMergeTest`、`MediaChangeBatchTest`、`PatchSnapshotTest`、`PinShortcutTest`、`RecycleBinTest`、`RestoreAllPathsTest` |
| `i18n` | `StringResourceCoverageTest` |
| `index` | `CaptureMergeTest`、`DefaultMediaRepositoryTest`、`FolderAggregateTest`、`IndexSnapshotReadyTest`、`PathRulesTest`、`SnapshotCacheTest` |
| `media` | `ExternalMediaNoticeTest`、`MediaStoreSourceTest`、`MimeKindTest`、`PortraitRulesTest` |
| `security` | `LockStoreTest`、`SecurityTest`、`UnlockThrottleTest` |
| `system` | `SystemIntentTest` |
| `ui` | `ClassicSwitchGeometryTest`、`ConflictBatchTest`、`CoverThumbnailTest`、`FixTakenAtDialogTest`、`FluentPaletteTest`、`FluentWrappersTest`、`GalleryBackNavTest`、`GalleryBottomBarTest`、`LibraryLaunchTest`、`Material2SkinTest`、`NavSlotLabelsTest`、`PriorityGateTest`、`SelectionChromeTest`、`SettingsBackStackTest`、`ShellMotionTest`、`TooltipMotionTest`、`UnlockFlowTest`、`VideoPlaybackBarTest`、`VideoThumbnailDiskCacheTest` |
| `ui/settings` | `FluentThemePresetsTest`、`ThemeColorUtilsTest`、`ThemeContrastTest` |
| `userdata` | `AppSettingsTest`、`ContentViewPreferencesTest`、`FavoriteStoreTest`、`FileSearchHistoryStoreTest`、`FolderUserStoreTest`、`MediaBackgroundTest`、`PhotoConfigStoreTest`、`ThumbnailCacheLimitSettingsTest`、`ViewerPreferencesTest` |
| `viewer` | `EditorEnterTest`、`OneToOneScaleTest`、`PanClampTest`、`VideoFramesTest`、`VideoPlaybackControlsTest`、`VideoZoomTest`、`ViewerActionPageTest`、`ViewerDecodeTest`、`ViewerFlingTest`、`ViewerGestureTest`、`ViewerPinchTest`、`ViewerPoseTest`、`ViewerSessionTest`、`ViewerSettleTest`、`ViewerWindowTest` |

## 7. 统计

| 项 | 数量 |
| --- | --- |
| `main` Kotlin 文件 | 199（其中 `ui/` 76，其余 11 个包 108，顶层 15） |
| `test` Kotlin 文件 | 97 |
| 资源目录语言 | 10 种语言 + 默认中文；`values-night` |
| 源文案 key | 约 700 条（`tools/i18n/translations.tsv`） |

## 8. 新增文件时同步

1. 新 `.kt` 文件：加入本文件对应包的表；若属于 `ui/`，同时更新 `docs/ui-inventory.md`。
2. 新资源：按第 5 节分类加入，或补一张表。
3. 新测试：按包加入第 6 节。
4. 行为或存储变化：改 `docs/project.md`；规则变化改 `AGENT.md`。
