# 界面组件与皮肤映射

业务屏幕只调用本文件的“包装组件”，不直接 `import androidx.compose.material`、`androidx.compose.material3` 的按钮类组件或 `com.microsoft.fluentui` 组件，也不写 `when (LocalThemeStyle.current)`。包装组件内部按 `LocalThemeStyle` 分三路：`ThemeStyle.Material3Expressive`（默认，路径不得改动）、`ThemeStyle.Material2`、`ThemeStyle.Fluent`。

## 1. 包装层文件与职责

| 文件 | 职责 | 皮肤分叉 |
| --- | --- | --- |
| `ui/AppControls.kt` | 按钮、图标按钮、开关、复选、单选、chip、滑块、分段/按钮组 | M3E / M2 / Fluent |
| `ui/AppInputs.kt` | `AppOutlinedTextField`、`AppSearchField`、`AppTopBar`（通用顶栏） | 三套 |
| `ui/AppFeedback.kt` | 进度条、加载指示器、Snackbar 宿主 | 三套 |
| `ui/AppSheet.kt` | `AppModalBottomSheet` | 三套 |
| `ui/AppAlertDialog.kt` | `AppAlertDialog`、`AppDialogButton` | 三套 |
| `ui/ExpressiveMenus.kt` | 下拉菜单、菜单分组、可勾选/可选择/动作项、分隔线 | 三套 |
| `ui/GalleryChrome.kt` | 底栏 `GalleryBottomBar`、`ToolIconButton`、下拉刷新、加载条、底栏预览 | 三套 |
| `ui/SelectionTopBar.kt` | 多选顶栏与溢出菜单 | M3E/M2/Fluent |
| `ui/PhotosTooltip.kt`、`ui/TooltipMotion.kt` | 提示气泡 | M2 独立气泡；Fluent 用宿主配色 |
| `ui/SystemBars.kt` | 对话框窗口系统栏、`NavigationBarsSpacer` 相关 | M2 / Fluent |
| `ui/M2Components.kt`、`M2ClassicSwitch.kt`、`M2WheelPicker.kt` | M2 专用构件 | 仅 M2 |
| `ui/FluentComponents.kt` | Fluent token 构件 | 仅 Fluent |
| `ui/Material2Skin.kt`、`Material2Palette.kt`、`Material2Motion.kt` | M2 宿主、配色、动效 | 仅 M2 |
| `ui/FluentSkin.kt`、`FluentPalette.kt` | Fluent 宿主、配色、角色 | 仅 Fluent |
| `ui/NextTheme.kt` | 根主题与嵌套 | 三套 |
| `ui/settings/SettingsComponents.kt` | 设置页顶栏、卡片/分组、行、对话框、颜色编辑 | 三套 |
| `ui/settings/AppearancePages.kt` | 外观页与配色页 | 三套 |
| `ui/settings/ThemeManager.kt`、`ThemeColorUtils.kt`、`M2ThemePresets.kt`、`FluentThemePresets.kt` | 设置字段、字体、预设、配色生成 | 按皮肤 |

## 2. 控件映射

| 包装组件 | 业务用于 | M3E | M2 | Fluent |
| --- | --- | --- | --- | --- |
| `AppButton` | 主操作 | `M3Button` | 平坦 `M2Button`（白字/深字） | `FluentButtonSurface(Filled)` |
| `AppFilledTonalButton` | 次级强调 | `M3FilledTonalButton` | M2 强调色色块 | `FluentButtonSurface(Tonal)`（Background1Selected） |
| `AppOutlinedButton` | 次级操作 | `M3OutlinedButton` | 平坦 `M2OutlinedButton` | `FluentButtonSurface(Outlined)` |
| `AppTextButton` | 文字/对话框按钮 | `M3TextButton` | `M2TextButton` | `FluentButtonSurface(Text)`（默认品牌前景） |
| `AppFilledIconButton` | 圆形填充图标按钮 | `M3FilledIconButton` | 圆形 `M2IconButton` | `FluentFilledIconAction` |
| `AppIconButton` | 普通图标按钮 | `M3IconButton` | `M2IconButton`（87% 墨色） | `FluentIconAction`（48dp 圆） |
| `AppSwitch` | 开关 | `M3Switch` | `M2ClassicSwitch` | `FluentToggleSwitch` |
| `AppCheckbox` | 复选 | `M3Checkbox` | `M2Checkbox` | `FluentCheckbox` |
| `AppRadioButton` | 单选圆点 | `M3RadioButton` | `M2RadioButton` | `FluentRadioButton` |
| `AppChoiceChip` | 选择 chip | `M3FilterChip` | `M2ChoiceChip` | `FluentChoiceChip`（自绘） |
| `AppSlider` | 滑块 | `M3Slider` | `M2Slider` | M3 宿主 + Fluent 配色 |
| `AppToggleButton` | 分段切换项 | `M3ToggleButton` | `M2ToggleSurface` | `FluentToggleSurface` |
| `AppButtonGroup` | 分段组 | M3 `ButtonGroup` | M2 分段 | Fluent 连通组 |
| `AppOutlinedTextField` | 输入框 | `M3OutlinedTextField` | 自绘 MD2 输入框 | `FluentTextField`（传 label/hint/error 字符串） |
| `AppTopBar`（`AppInputs.kt`） | 通用顶栏 | `M3TopAppBar` | 自绘 56dp | `FluentAppBar` |
| `AppSearchField` | 搜索栏 | M3 宿主 | 自绘 | Fluent token 搜索栏 |
| `AppLinearProgressIndicator` | 进度条 | M3 | M2 | Fluent |
| `AppLoadingIndicator` | 加载指示 | M3 Expressive | M2 圆 | Fluent 圆 |
| `AppContainedLoadingIndicator` | 容器内加载 | M3 | M2 | Fluent |
| `AppSnackbarHost` | 提示条 | M3 | 自绘 MD2 | 自绘 Fluent |
| `AppAlertDialog` | 对话框 | `AlertDialog` | 自绘 MD2 | `FluentDialog` |
| `AppDialogButton` | 对话框按钮 | 文本按钮 | 12×4 内距 2dp 圆角 | 文本按钮（品牌/危险） |
| `AppModalBottomSheet` | 底部面板 | M3 宿主 | 真实 `M2ModalBottomSheetLayout`（32% 遮罩、300ms、16dp 阴影） | M3 宿主 + Fluent 顶角/遮罩/拖柄 |
| `ExpressiveDropdownMenu` | 下拉菜单 | M3 Expressive | MD2 菜单 | Fluent 菜单行 |
| `GalleryBottomBar` | 底栏 | 悬浮/停靠 M3 | 停靠 MD2 | 悬浮胶囊/停靠 TabBar |
| `AppPullToRefreshBox` | 下拉刷新 | M3 | M3 | M3 宿主 + Fluent 指示器 |

## 3. 设置页组件（`ui/settings/SettingsComponents.kt`）

| 组件 | M3E | M2 | Fluent |
| --- | --- | --- | --- |
| `AppTopBar` | `LargeTopAppBar`（152dp） | 自绘 56dp，4dp 阴影 | `FluentAppBar(Large)` + Canvas 底 |
| `AppSettingsCard` | tonal `Surface`，横向 16、纵向 8 | 无卡片（直出内容） | `FluentCard`，横向 16、纵向 8 |
| `AppSettingsSection(title, value, content)` | `AppSettingsCard` + 分组标题在内 | 同左 | 标题在卡片外（Body1Strong 16dp 左线、可选右侧值）+ `FluentCard` |
| `PreferenceGroupHeader` | 卡片内 14sp 主色标题 | 卡片外 12sp 主色标题 | （已由 `AppSettingsSection` 取代，不单独用于 Fluent） |
| `SettingsDivider(startInset)` | 空操作 | 1dp 12% 分隔线 | `FluentSectionDivider` |
| `SettingsItemRow`（内部） | M3 `ListItem` | 56/72dp 行，图标槽 56dp | 56/68dp 行、16/12 内距、Body1/Caption1、可选 chevron/强调/Danger |
| `SettingsMenuItem` | 行 | 行 | 行 + 可选 `showChevron`、`emphasized`、`danger` |
| `SettingsSwitchItem` | 行 + 开关 | 行 + 开关 | 行 + 静态 `FluentToggleSwitch` |
| `SettingsListItem` | 行 + 对话框 | 行 + 对话框 | 行（尾部 chevron）+ 单选列表对话框 |
| `SettingsEditItem` | 行 + 输入对话框 | 同左 | 行 + `FluentTextField` 对话框 |
| `SettingsColorEditItem` | 行 + HEX 对话框 | 同左 | 行（尾随色点）+ HEX 对话框 |
| `SelectListDialog` | LazyColumn 单选/点击行 | 56dp 单选行 | `FluentDialogListRow`（52dp，radio 或 chevron） |
| `InputDialog` | `AppAlertDialog` + `AppOutlinedTextField` | 同左 | 同左（Fluent 输入框） |
| `NavigationBarsSpacer` | 导航栏 insets 占位 | 同左 | 同左 |

## 4. 页面里的元素 → 包装组件

| 页面元素 | 用到的包装组件 / 构件 |
| --- | --- |
| 设置行（导航、选择、开关、动作） | `SettingsMenuItem`、`SettingsListItem`、`SettingsSwitchItem`、`SettingsEditItem`、`SettingsColorEditItem` |
| 设置分组 | `AppSettingsSection`（Fluent 首选）、`AppSettingsCard` + `PreferenceGroupHeader`（M3E/M2 旧页面可用） |
| 设置单选组 | 设置行 `SelectListDialog`；Fluent 页内直接 `FluentRadioRow`（仅外观/方向/安全/配色页） |
| 数据页按钮组 | `AppButton`（唯一主操作）+ `AppOutlinedButton` + `SettingsMenuItem(danger/showChevron)` |
| 外观页网格 | M3E `ThemeModeGrid` / `ThemeStyleGrid` / `ThemePresetGrid`；M2 `M2RadioRow`；Fluent `FluentRadioRow` |
| 配色页 | M3E 网格；M2 列表 + 预览卡；Fluent 品牌预设单选行 + 自定义行 + `SettingsColorEditItem` |
| 多选顶栏/溢出菜单 | `SelectionTopBar`、`SelectionOverflowMenu`、`ExpressiveCheckableItem` 等 |
| 内容网格工具栏 | `ContentGridScreen` 内顶栏 + `ContentDisplayDialog` |
| 查看器动作 | `ViewerScreen` 内图标按钮（`AppIconButton`/`ViewerIconButton`）+ `VideoPlaybackBar` |
| 编辑器工具栏/参数条 | `ImageEditorScreen` 内工具选择、`AppToggleButton`/`AppButtonGroup`、`AppSlider`/`FlatSlider`、`BrushColorSheet` |
| 对话框（确认/输入/单选/多选） | `AppAlertDialog` + `AppDialogButton` + `AppOutlinedTextField`/`SelectListDialog`/`InputDialog` |
| 底部面板 | `AppModalBottomSheet` + `AppSheetTitle` + `M2SheetDivider`（Fluent 分支） |
| 提示条 | `AppSnackbarHost` |
| 下拉刷新 | `AppPullToRefreshBox` |
| 底栏 | `GalleryBottomBar` |
| 顶栏 | `AppTopBar`（`AppInputs.kt` 通用 / `SettingsComponents.kt` 设置页） |
| 加载/扫描条 | `LibraryLoading`、`LibraryScanBar`、`AppLinearProgressIndicator`、`AppLoadingIndicator` |

## 5. 新增包装组件时的检查表

1. 函数签名的参数只用 `Color`、`Dp`、`Shape`、`TextStyle`、`@Composable` 槽位等通用类型，不暴露 M3/M2/Fluent 具体类型（除非已有先例，如 `Shape` 可选参数）。
2. 三个分支顺序固定：`ThemeStyle.Material2` 在前、`ThemeStyle.Fluent` 在后、`else` 保留原 M3E 调用且**不改动**。
3. 文字/图标颜色通过 `CompositionLocalProvider(LocalContentColor, LocalTextStyle)` 注入，让调用点的 M3 `Text`/`Icon` 自动取色。
4. 读 `LocalThemeStyle.current` 只写一次到局部变量。
5. 语义（`role`、`contentDescription`、`toggleable`/`selectable`）三套一致；Fluent 选项行由内部自绘 radio/checkbox 并传 `onCheckedChange = null`，保持单个可点节点。
6. 尺寸/圆角/透明度放到 `FluentTokens`/`M2Tokens`，不在调用点写死。
7. 若组件带 Fluent 尺寸/间隔语义，补 `FluentWrappersTest` 断言；涉及颜色的补 `FluentPaletteTest` / `ThemeContrastTest`。
8. 在本文件第 2/3 节加一行，并在 `docs/ui-inventory.md` 第 4 节登记。
