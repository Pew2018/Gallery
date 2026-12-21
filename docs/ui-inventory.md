# UI 清单

本文件列出 `ui/` 的全部屏幕、弹层、工具栏和可复用组件，以及它们各自使用的包装组件。皮肤分叉的规则见 `docs/widget-wrapper-matrix.md` 和 `docs/adding-a-skin.md`。

“皮肤感知”一列：**否**表示从不读 `LocalThemeStyle`，只通过包装组件自动跟随；**是**表示文件内有 `LocalThemeStyle`/`ThemeStyle` 分支（集中包装层或设置/查看器等已登记位置）。

## 1. 屏幕（Pages）

| 屏幕 | 入口函数 | 入口文件 | 所属窗口 | 皮肤感知 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 权限说明 | `AccessHome` | `ui/AccessHome.kt` | `NextActivity` | 是 | 首次授权引导、所有文件访问入口 |
| 相册首页 | `FolderListHome` | `ui/FolderListHome.kt` | `NextActivity` / `FolderActivity` / `StandaloneLibraryActivity` | 是（仅尺寸/布局） | 相册网格/列表、置顶、隐藏、排除、排序入口 |
| 全部、内容网格 | `ContentGridScreen` | `ui/ContentGridScreen.kt` | `FolderActivity` 等 | 是 | 网格/列表/分组、日期条、快速拖动条、筛选 |
| 收藏 | `FavoritesHome` | `ui/FavoritesHome.kt` | `NextActivity` 等 | 是 | 收藏媒体与收藏相册双页；Fluent/M2 页签形态不同 |
| 搜索结果 | `SearchScreen` | `ui/SearchScreen.kt` | `SearchActivity` | 是 | 全部/相册/文件结果、筛选、最近搜索 |
| 查看器 | `ViewerScreen` | `ui/ViewerScreen.kt` | `NextActivity` / `FolderActivity` 等 | 是 | 图片/视频全屏、缩放、详情、视频播放栏、飞入/返回动画 |
| 图片编辑器 | `ImageEditorScreen` | `ui/editor/ImageEditorScreen.kt` | `EditorActivity` | 是 | 裁剪/旋转/翻转/改尺寸/绘制，视频拒绝页 |
| 照片配置列表 | `PhotoConfigsHome` | `ui/PhotoConfigsHome.kt` | `PhotoConfigsActivity` | 是 | 配置卡片、编辑/删除、锁 |
| 照片配置编辑 | `PhotoConfigEditor` | `ui/PhotoConfigEditor.kt` | `PhotoConfigEditorActivity` | 是 | 名称、来源、保护开关 |
| 设置 | `SettingsScreen` | `ui/SettingsScreen.kt` | `SettingsActivity` | 是 | 首页 + 浏览/查看/数据子页；安全放在 `SecurityScreens` |
| 外观与主题 | `AppearanceSettingsPage`、`ThemeColorsPage` | `ui/settings/AppearancePages.kt` | `SettingsActivity` | 是 | 三套皮肤的首页与配色页 |
| 安全设置 | `SecuritySettingsContent`（`HiddenFoldersSection`、`ExcludedSection` 等） | `ui/SecurityScreens.kt` | `SettingsActivity` | 是 | 解锁方式、六把锁开关、隐藏/排除列表、凭据设置流程 |
| 文件夹选择器 | `FolderPickerActivity` | `FolderPickerActivity.kt` | 独立 Activity | 是 | 复制/移动的目标选择、重名策略 |
| 解锁页/弹窗 | `AppUnlockPage`、`LibraryUnlockPage`、`UnlockDialog` | `ui/UnlockScreens.kt` | 覆盖在 `NextActivity` 等之上 | 是 | PIN/图案/生物识别、限流 |
| 系统失败页 | `ExternalViewFailedScreen` | `ui/SystemScreens.kt` | `SystemScreens` | 否 | 外部 VIEW 失败 |
| 小部件配置 | `WidgetConfigureScreen` | `ui/SystemScreens.kt` | 小部件配置 | 否 | 选择小部件绑定的文件夹 |

## 2. 弹层、对话框与底部面板

| 组件 | 文件 | 宿主包装 | 说明 |
| --- | --- | --- | --- |
| `AppAlertDialog` / `AppDialogButton` | `ui/AppAlertDialog.kt` | 自身 | 全应用统一对话框外壳：M3E `AlertDialog`、M2 MD2 对话框、Fluent `FluentDialog` |
| `AppModalBottomSheet` | `ui/AppSheet.kt` | `ModalBottomSheet` | 重名冲突、详情、编辑器、照片配置等底部面板；形状/拖柄/容器色按皮肤 |
| `ConflictSheet` | `ui/ConflictSheet.kt` | `AppModalBottomSheet` + 技能行 | 复制/移动同名处理（重命名/跳过/覆盖） |
| `ContentDisplayDialog` | `ui/ContentDisplayDialog.kt` | `AppAlertDialog` | 网格工具栏“筛选/分组/视图”面板 |
| `FixTakenAtDialog` | `ui/FixTakenAtDialog.kt` | `AppAlertDialog` + 自绘日历/输入 | 修正拍摄日期时间；M2 有独立日历/时钟步骤 |
| `ResizeDialog` | `ui/ResizeDialog.kt` | `AppAlertDialog` | 改尺寸输入 |
| `SearchFilterDialog` | `ui/SearchFilterDialog.kt` | `AppAlertDialog` | 搜索筛选（范围/类型/相册/时间/收藏/排序） |
| `UnlockDialog` / `UnlockFlow` | `ui/UnlockScreens.kt`、`ui/UnlockFlow.kt` | `Dialog` | 解锁提示与限流 |
| `BrushColorSheet` | `ui/editor/BrushColorSheet.kt` | `AppModalBottomSheet` | 画笔颜色、马赛克/模糊、预设色 |
| `ResizeSheet` | `ui/editor/ImageEditorScreen.kt` | 同上 | 改尺寸底部面板 |
| 视频播放栏 | `ui/VideoPlaybackBar.kt` | 内嵌查看器 | 播放/暂停、静音、循环、倍速、逐帧导出 |
| 照片配置来源行 | `ui/PhotoConfigEditor.kt`（`FluentPhotoSourceRow`） | 页面内 | 选中后展开保护开关 |
| 画廊详情 | `ui/ViewerScreen.kt`（详情内容） | `AppModalBottomSheet` | 文件名、路径、大小、日期、相机信息 |

## 3. 工具栏与导航

| 组件 | 文件 | 说明 |
| --- | --- | --- |
| `AppTopBar` / `AppSearchField` | `ui/AppInputs.kt` | 通用顶栏与搜索框；M3E 用 `LargeTopAppBar` 等，M2 56dp 栏，Fluent `FluentAppBar` |
| 设置页顶栏 | `ui/settings/SettingsComponents.kt` 的 `AppTopBar` | M2 自绘 56dp、Fluent `Large` AppBar + Canvas 背景 |
| `GalleryBottomBar` | `ui/GalleryChrome.kt` | 底栏：M3E 浮动/停靠、M2 停靠、Fluent 浮动胶囊/停靠 `TabBar` |
| `GalleryNavCapsuleRow` | `ui/GalleryChrome.kt` | 底栏预览（浏览设置页使用），Fluent 为 Surface 胶囊轨道 |
| `SelectionTopBar` / `SelectionOverflowMenu` | `ui/SelectionTopBar.kt` | 多选顶栏、溢出菜单、分组标题 |
| 网格顶栏（筛选、排序、搜索、三点） | `ui/ContentGridScreen.kt` | 三点打开 `ContentDisplayDialog` |
| 搜索顶栏 | `ui/SearchScreen.kt` | 搜索框 + 筛选入口 |
| 查看器顶栏/底栏 | `ui/ViewerScreen.kt` | 返回、详情、编辑、收藏、分享、删除 |
| 编辑器顶栏/工具栏 | `ui/editor/ImageEditorScreen.kt` | 保存、重置、撤销、工具选择、参数行 |
| `PhotosTooltip` | `ui/PhotosTooltip.kt` | 提示气泡；M2 有独立样式 |
| `SortMenus`（`SortDirectionMenuGroup`） | `ui/SortMenus.kt` | 排序菜单组 |
| `AppPullToRefreshBox` | `ui/GalleryChrome.kt` | 下拉刷新；M3E/M2 原宿主，Fluent 换肤指示器 |
| `LibraryLoading` / `LibraryScanBar` / `LibraryLoadGate` | `ui/GalleryChrome.kt` | 加载占位与扫描条 |

## 4. 可复用组件（包装层）

> 这些是“写业务屏幕时应该调的”，不要直接调 `androidx.compose.material` / `androidx.compose.material3` / `com.microsoft.fluentui` 的按钮类组件。完整参数见各文件。

### 4.1 控件（`ui/AppControls.kt`、`ui/AppInputs.kt`）

| 包装函数 | M3E | M2 | Fluent |
| --- | --- | --- | --- |
| `AppButton` | `M3 Button` | 平坦 `M2Button` | `FluentButtonSurface(Filled)` |
| `AppFilledTonalButton` | `M3FilledTonalButton` | M2 强调色色块 | `FluentButtonSurface(Tonal)`（Background1Selected 中性底） |
| `AppOutlinedButton` | `M3OutlinedButton` | 平坦 `M2OutlinedButton` | `FluentButtonSurface(Outlined)` |
| `AppTextButton` | `M3TextButton` | `M2TextButton` | `FluentButtonSurface(Text)`，默认品牌前景 |
| `AppFilledIconButton` | `M3FilledIconButton` | 圆形 `M2IconButton` | `FluentFilledIconAction` |
| `AppIconButton` | `M3IconButton` | `M2IconButton`（87%） | `FluentIconAction`（48dp 圆、按压 Background1Pressed） |
| `AppSwitch` | `M3Switch` | `M2ClassicSwitch` | `FluentToggleSwitch`（行内静态视觉） |
| `AppCheckbox` | `M3Checkbox` | `M2Checkbox` | `FluentCheckbox`（40dp 槽 + 20dp 视觉） |
| `AppRadioButton` | `M3RadioButton` | `M2RadioButton` | `FluentRadioButton` |
| `AppChoiceChip` | `M3FilterChip` | `M2ChoiceChip` | 自绘 `FluentChoiceChip` |
| `AppSlider` | `M3Slider` | `M2Slider` | M3 宿主 + Fluent 配色 |
| `AppToggleButton` | `M3ToggleButton` | `M2ToggleSurface` | `FluentToggleSurface` |
| `AppButtonGroup` | M3 `ButtonGroup` | M2 分段 | Fluent 连通按钮组 |
| `appConnectedButtonSpacing()` | M3 connected 间距 | 0 | M3 connected 间距 |
| `AppOutlinedTextField` | `M3OutlinedTextField` | 自绘 MD2 输入框 | `FluentTextField`（label/hint/error 为字符串参数） |
| `AppTopBar` | `M3TopAppBar` | 自绘 | `FluentAppBar` |
| `AppSearchField` | M3 宿主 | 自绘 | Fluent token 搜索栏 |

### 4.2 反馈（`ui/AppFeedback.kt`）

| 包装函数 | M3E | M2 | Fluent |
| --- | --- | --- | --- |
| `AppLinearProgressIndicator` | `M3LinearProgressIndicator` | `M2LinearProgressIndicator` | `FluentLinearProgressIndicator` |
| `AppLoadingIndicator` | `M3 LoadingIndicator` | 40dp M2 圆 | `FluentCircularProgressIndicator` |
| `AppContainedLoadingIndicator` | `M3ContainedLoadingIndicator` | 容器内 M2 | Fluent 容器 |
| `AppSnackbarHost` | `M3SnackbarHost` | 自绘 MD2 Snackbar | 自绘 Fluent Snackbar（圆角 8dp、12dp 边距） |

### 4.3 对话框、面板、菜单

| 包装层 | M3E | M2 | Fluent |
| --- | --- | --- | --- |
| `AppAlertDialog`（`ui/AppAlertDialog.kt`） | `AlertDialog` | MD2 对话框（最大 310dp、4dp 圆角、24dp 内距） | `FluentDialog`（Background2、8dp 圆角、24dp 内距，动作按钮 FlowRow 右对齐） |
| `AppDialogButton` | 文本按钮 | 12×4 内距、2dp 圆角 | 文本按钮（品牌色，危险操作 Danger） |
| `AppModalBottomSheet`（`ui/AppSheet.kt`） | M3 宿主 | 32% 黑遮罩、4dp 顶角 | 8dp 顶角、40% 黑遮罩、`FluentSheetHandle` |
| `ExpressiveDropdownMenu`、`ExpressiveMenuGroup`、`ExpressiveCheckableItem`、`ExpressiveSelectableItem`、`ExpressiveActionItem`、`ExpressiveMenuSectionDivider`（`ui/ExpressiveMenus.kt`） | M3 Expressive 菜单 | MD2 菜单（14sp、4dp 圆角、遮罩 32% 黑） | `FluentMenuRow`（12/8 内距、Body1） |

### 4.4 导航与外观

| 组件 | 文件 | 说明 |
| --- | --- | --- |
| `GalleryBottomBar` | `ui/GalleryChrome.kt` | 三套皮肤各自的底栏实现 |
| `ToolIconButton` | `ui/GalleryChrome.kt` | 顶栏图标按钮，按皮肤取尺寸/颜色 |
| `AppPullToRefreshBox` | `ui/GalleryChrome.kt` | 下拉刷新 |
| `AppTopBar` | `ui/AppInputs.kt` | 见 4.1 |
| `AppSettingsCard` / `AppSettingsSection` / `SettingsDivider` / `PreferenceGroupHeader` / `SettingsMenuItem` / `SettingsSwitchItem` / `SettingsListItem` / `SettingsEditItem` / `SettingsColorEditItem` / `SelectListDialog` / `InputDialog` | `ui/settings/SettingsComponents.kt` | 设置页专用组件；Fluent 用 `FluentCard` + 外置标题 |
| `SelectionTopBar` | `ui/SelectionTopBar.kt` | 多选顶栏 |
| `FontTier` | `ui/FontTier.kt` | 字体档位（Comfortable/Large） |
| `ImeDismiss` | `ui/ImeDismiss.kt` | 全屏查看器收起输入法 |

### 4.5 皮肤专用构件（业务屏幕不要直接调用）

| 文件 | 构件 |
| --- | --- |
| `ui/FluentComponents.kt` | `FluentCard`、`FluentSectionDivider`、`FluentDivider`、`FluentIconWell`、`FluentButtonSurface`、`FluentIconAction`、`FluentFilledIconAction`、`FluentToggleSurface`、`FluentToggleSwitch`、`FluentCheckbox`、`FluentRadioButton`、`FluentRadioRow`、`FluentDialogListRow`、`FluentMenuRow`、`FluentChoiceChip`、`FluentSheetHandle`、`rememberFluentAppBarTokens`、`fluentSoftShadow` |
| `ui/M2Components.kt` | `M2RadioRow`、`M2ChoiceChip`、`M2FixedTabRow`、`M2SingleChoiceSheet`、`M2SheetHeader`、`M2SheetDivider`、`M2SliderPreference`、`AppBadgeChip`、`AppSheetTitle`、`M2DialogEntrance` |
| `ui/M2ClassicSwitch.kt`、`ui/M2WheelPicker.kt` | M2 开关、M2 滚轮选择器 |

## 5. 页面外壳与动画

| 文件 | 作用 |
| --- | --- |
| `ui/GalleryLibrary.kt` | 主界面骨架：底栏、页面切换、浮动底栏 inset、Standalone 外壳 |
| `ui/GalleryBackNav.kt` | 底栏根页与嵌套返回栈 |
| `ui/GalleryDestination.kt` | 页面目标枚举 |
| `ui/LibraryLaunch.kt`、`ui/LibrarySession.kt` | 库页启动与进程内会话 |
| `ui/ShellMotion.kt`、`ui/FlightClock.kt`、`ui/ViewerLanding.kt` | 页面切换与查看器飞行动的数值 |
| `ui/PredictiveBackDismiss.kt` | 预测式返回手势 |
| `ui/MediaBackdrop.kt` | 查看器背景色（含亮色主题下的深色 matte） |
| `ui/EditorEnterOverlay.kt` | 查看器 → 编辑器同窗口转场遮罩 |
| `ui/UnlockFlow.kt` | 解锁流程状态机 |
| `ui/FontTier.kt` | 字体档位与尺寸降级 |
| `ui/SystemBars.kt` | 对话框窗口系统栏、导航栏 spacer |
| `ui/UserDateFormat.kt` | 日期分组标签与用户日期格式 |

## 6. 网格、选择与缩略图

| 文件 | 作用 |
| --- | --- |
| `ui/CoverThumbnail.kt` | 封面/网格/查看器缩略图（内存 mtime|path 键） |
| `ui/VideoThumbnailDiskCache.kt` | 视频首帧磁盘 L2 缓存 |
| `ui/SelectionThumb.kt`、`SelectionDragModifier.kt`、`SelectionSaver.kt` | 选择角标、拖动选择、选择存活 |
| `ui/CellBoundsStore.kt` | 查看器飞行的缩略图边界 |
| `ui/EphemeralLazyState.kt` | 进程内重建时的临时 Lazy 状态 |
| `ui/PriorityGate.kt` | 列表加载优先级闸门 |
| `ui/PickerState.kt`、`ui/PickerContract.kt` | 文件夹/文件选择器状态与结果契约 |
| `ui/GalleryChrome.kt` | 底栏、下拉刷新、加载闸门与扫描条 |

## 7. 查看器与编辑器子组件

| 文件 | 文件内主要 Composable |
| --- | --- |
| `ui/ViewerScreen.kt` | `ViewerScreen`、`ImagePage`、`VideoPage`、`VideoTransportChrome`、`M2ViewerDetailsContent`、`ViewerIconButton`、`DetailLine`、`M2DetailRow`/`M2DetailSection` |
| `ui/VideoPlaybackBar.kt` | `VideoPlaybackBar`、`TransportIconButton`、`TransportToggle`、`ExportFrameButton` |
| `ui/editor/ImageEditorScreen.kt` | `ImageEditorScreen`、`EditorToolPicker`、`CropControls`、`CropOverlay`、`DrawControls`、`ResizeSheet`、`BrushSwatch`、`CustomColorSwatch`、`VideoEditRejectedScreen` |
| `ui/editor/BrushColorSheet.kt` | `BrushColorSheet`、`ColorWheel`、`HexField` |
| `ui/editor/FlatSlider.kt` | `FlatSlider`（M2/Fluent 共用宿主） |
| `ui/editor/ImageEditorViewModel.kt` | 编辑器状态与位图操作 |

## 8. 按皮肤登记的页面级分叉

业务屏幕原则上不写风格判断；下列页面因为皮肤结构差异（布局/形态而非颜色）在文件内直接读了 `LocalThemeStyle`，改动皮肤结构时需要一并检查：

| 页面 | 分叉点 |
| --- | --- |
| `SettingsScreen.kt` | 设置首页/浏览/查看/数据/方向/对话框在各皮肤下的结构 |
| `SecurityScreens.kt` | 安全设置分区、凭据流程 |
| `settings/AppearancePages.kt` | 外观/配色页（M3E 网格、M2 列表、Fluent 单选列表） |
| `settings/SettingsComponents.kt` | 顶栏、卡片、分组、行、对话框 |
| `GalleryChrome.kt` | 底栏各形态、顶栏、下拉刷新 |
| `SelectionTopBar.kt` | 多选顶栏 |
| `FavoritesHome.kt` | 收藏页签形态 |
| `ContentGridScreen.kt` | 网格表头、日期胶囊、缺失页 |
| `SearchScreen.kt` | 搜索栏、结果行 |
| `ViewerScreen.kt` | 查看器 chrome、详情、背景 |
| `VideoPlaybackBar.kt` | 播放控件颜色/尺寸 |
| `FixTakenAtDialog.kt` | M2 独立日历/时钟步骤 |
| `PhotoConfigsHome.kt`、`PhotoConfigEditor.kt` | 照片配置卡片/来源行 |
| `editor/ImageEditorScreen.kt`、`editor/BrushColorSheet.kt`、`editor/FlatSlider.kt` | 编辑器 chrome、颜色面板、滑块 |

## 9. 维护

- 新增屏幕/弹层/组件：在对应表加入一行，并写明皮肤感知情况和使用的包装组件。
- 删除或改名：同步 `docs/file-inventory.md` 与 `docs/widget-wrapper-matrix.md`。
- 新增包装组件：先在 `docs/widget-wrapper-matrix.md` 登记三套皮肤的映射，再写进本文件第 4 节。
