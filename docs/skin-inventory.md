# 皮肤清单

Gallery 有三套皮肤，由 `ThemeManager.themeStyle`（`app_settings.json` 的 `themeStyle` 字段）选择：

| 皮肤 | `ThemeStyle` | 存储值 | 说明 |
| --- | --- | --- | --- |
| Material 3 Expressive（默认） | `Material3Expressive` | `m3e` | 原路径不得改动 |
| Material 2 | `Material2` | `m2` | 集中包装层实现，仿 TiebaLite MD2 |
| Fluent | `Fluent` | `fluent` | Fluent UI v2 + Windows 11 设置结构 |

`LocalThemeStyle` 由 `NextTheme` 提供，只有集中包装层和已登记的页面级分叉文件可以读它；业务屏幕不写风格判断。

## 1. 主题管线总览（`ui/NextTheme.kt`）

```
ThemeManager.themeStyle
        │
        ├── m3e ─── rememberAppColorScheme（monet / 预设 / 自定义 + 调色风格）
        │            MaterialExpressiveTheme(motion = expressive, typography = AppTypography)
        │
        ├── m2 ──── rememberM2ThemePalette（m2ThemeColorSource / m2CustomAccentHex / monet）
        │            MaterialExpressiveTheme(motion = Material2MotionScheme, typography = AppTypographyM2)
        │              └── Material2Theme(colors, roles)  ← 嵌套 MaterialTheme + LocalM2Roles
        │
        └── fluent ─ rememberFluentThemePalette（fluentThemeColorSource / fluentCustomAccentHex）
                     MaterialExpressiveTheme(motion = expressive, typography = AppTypographyFluent)
                       └── FluentThemeHost(palette, darkTheme)  ← FluentTheme(aliasTokens, themeMode) + LocalFluentRoles
```

- 系统栏图标明暗在 `NextTheme` 里统一设置；查看器/对话框通过 `LocalSystemBarAppearance` 发布覆盖值。
- 窗口背景用解析后的 `colorScheme.surface` 绘制，避免冷启动白闪。
- Activity 不在 `configChanges` 拦截 `uiMode`；系统深浅色切换会重建 Activity（语言包装、对话框、系统栏一起更新）。

## 2. Material 3 Expressive（默认）

| 项 | 内容 |
| --- | --- |
| 颜色源 `themeColorSource` | `monet`（壁纸，Android 12+ 动态色）、内置预设（`ThemeColorUtils.presets`，分组 `ThemeFamily`：SWEET / NATURE / DREAM / PRIDE）、`custom`（`customAccentHex`） |
| 调色风格 `paletteStyleId` | `ThemeColorUtils.paletteStyleFor`；`monet` 时禁用并显示提示 |
| 配色生成 | `ThemeColorUtils.generateColorScheme(source, isDark, style, customAccentArgb)` |
| 字体 | `AppTypography`（`ui/settings/ThemeManager.kt`） |
| 动效 | `MotionScheme.expressive()`（固定） |
| 形状 | `MaterialExpressiveTheme` 默认形状 |
| 自定义 HEX | `customAccentHex` |
| 底栏 | `floatingBottomBar` 控制悬浮胶囊 / 停靠 |
| 分叉 | 无独立文件；所有包装组件的 `else` 分支 |

## 3. Material 2（`ThemeStyle.Material2`）

### 3.1 文件

| 文件 | 作用 |
| --- | --- |
| `ui/Material2Palette.kt` | `M2SeedSet`、`M2ThemePalette`、`M2Roles`、`m2SeedSetFor`、`m2SeedSetForPreset`、`dynamicM2Seeds`、`buildM2ThemePalette`、`m2WhiteTextFill`、`relativeLuminanceArgb`、`contrastArgb` |
| `ui/Material2Skin.kt` | `LocalM2Roles`、`LocalM2TopBarContentColor`、`Material2Theme`、`M2Tokens`、`m2Typography()`、`M2SlotLocals`、`M2TopBarSlotLocals`、`M2LayerLocals`、`appSheetShape/DragHandle/ContainerColor` |
| `ui/Material2Motion.kt` | `Material2Motion`（150/250/300ms、`cubic-bezier(0.4,0,0.2,1)`）、`Material2MotionScheme` |
| `ui/M2Components.kt` | `M2RadioRow`、`M2ChoiceChip`、`M2FixedTabRow`、`M2SingleChoiceSheet`、`M2SheetHeader`、`M2SheetDivider`、`M2SliderPreference`、`M2DialogEntrance`、`AppBadgeChip`、`AppSheetTitle` |
| `ui/M2ClassicSwitch.kt` | `M2ClassicSwitch`（经典 MD2 开关） |
| `ui/M2WheelPicker.kt` | `M2WheelPicker` |
| `ui/SystemBars.kt` | M2/Fluent 对话框窗口系统栏 |
| `ui/settings/M2ThemePresets.kt` | `M2ThemeGroup`（OXYGEN 经典配色 11 个；MATERIAL Material Design 配色 12 个）、`M2ThemeColorUtils` |
| 包装层分叉 | `ui/AppControls.kt`、`AppInputs.kt`、`AppFeedback.kt`、`AppSheet.kt`、`AppAlertDialog.kt`、`ExpressiveMenus.kt`、`GalleryChrome.kt`、`SelectionTopBar.kt`、`ui/settings/SettingsComponents.kt` 等 |

### 3.2 配色

- 颜色源 `m2ThemeColorSource`（默认 `m2_material_blue`），可选 `monet`、`custom`（`m2CustomAccentHex`），23 个预设分两组（OXYGEN 11 个 / MATERIAL 12 个）。
- 单一强调色：`tertiary` 及容器别名到该强调色；`accentText` 为可读深色/亮色。
- 亮色：主色填充用种子（白字可读归一化）；深色：200 调亮种子填充 + 深字。
- 表面：亮色 `#FAFAFA`/`#FFFFFF`，深色 `#121212`；错误色 `#B00020` / `#CF6679`。
- M2 子树关闭 `DefaultElevationOverlay`（表面用调色板最终色，不被抬亮）。
- `M2Roles` 字段：`topBar`、`onTopBar`、`onTopBarSecondary`、`statusBar`、`topBarSurface`、`onTopBarSurface`、`settingsTopBar`、`settingsStatusBar`、`onSettingsTopBar`、`onSettingsTopBarSecondary`、`accentFill`、`onAccentFill`、`accentText`、`accentMuted`、`onAccentMuted`、`selectedBg`、`onSelectedBg`、`chip`、`onChip`、`progressColor`、`bottomBar`、`bottomBarSurface`、`onBottomBarSurface`、`card`、`floorCard`、`divider`、`shadow`、`indicator`、`unselected`、`placeholder`、`selected`、`viewerStage`、`viewerStageDark`、`viewerChrome`。

### 3.3 尺寸与文字（`M2Tokens`）

| 项 | 值 |
| --- | --- |
| 强调层级 | 87% / 60% / 38% |
| 圆角 | 4dp |
| 顶栏 | 56dp，4dp 阴影 |
| 菜单 | 48dp 行高、14sp、8dp 圆角/可选、遮罩 32% 黑 |
| 按钮/芯片/页签 | 36dp / 32dp / 48dp |
| 设置行 | 56dp 单行、72dp 双行、图标槽 56dp、图标 36dp |
| 对话框 | 最大宽 310dp、内边距 24dp、间距 16dp、按钮 2dp 圆角、12×4 内距 |
| 面板 | 遮罩 32% 黑、4dp 顶角、56dp 标题栏、16dp 内距 |
| 分隔线 | 12% |

### 3.4 结构特征

- 底栏始终停靠；`floatingBottomBar` 对 M2 无效。
- 设置页为扁平列表（无卡片），分组标题为 12sp 强调色、分隔线 1dp 12%、行 56/72dp。
- 外观页隐藏“配色风格”卡片；配色页为两组 56dp 单选行（28dp 色圆 + radio）。

## 4. Fluent（`ThemeStyle.Fluent`）

### 4.1 文件

| 文件 | 作用 |
| --- | --- |
| `ui/FluentPalette.kt` | `FluentThemePalette`、`FluentRoles`、`buildFluentBrandRamp`、`GalleryAliasTokens`、`buildFluentTypography`、`buildFluentThemePalette`、`buildFluentThemePaletteForSource` |
| `ui/FluentSkin.kt` | `LocalFluentRoles`、`LocalFluentTopBarContentColor`、`FluentTokens`、`rememberFluentThemePalette`、`rememberFluentPreviewPalette`、`FluentThemeHost` |
| `ui/FluentComponents.kt` | 见第 4.3 节 |
| `ui/settings/FluentThemePresets.kt` | 8 个品牌预设 + `FluentThemeColorUtils` |
| 包装层分叉 | `AppControls.kt`、`AppInputs.kt`、`AppFeedback.kt`、`AppSheet.kt`、`AppAlertDialog.kt`、`ExpressiveMenus.kt`、`GalleryChrome.kt`、`SelectionTopBar.kt`、`settings/SettingsComponents.kt` 等 |

### 4.2 配色

- 颜色源 `fluentThemeColorSource`（默认 `fluent_blue`），只有 8 个品牌预设（蓝/青绿/绿/紫/橙/红/粉/靛蓝）+ `custom`（`fluentCustomAccentHex`），无壁纸源。
- `GalleryAliasTokens` 只替换 Fluent `brandColor` 16 阶 ramp（`Color10…Color160`），由 materialKolor HCT 生成；Color80 保证白字 ≥ 4.5:1，深色用 Color100 主填充。
- 中性/状态色使用 Fluent 默认 `AliasTokens`。
- `FluentRoles` 字段：`topBar`、`onTopBar`、`onTopBarSecondary`、`statusBar`、`settingsPage`、`settingsTopBar`、`settingsStatusBar`、`textSecondary`、`textDisabled`、`dangerText`、`bottomBar`、`onBottomBar`、`onBottomBarSelected`、`indicator`、`sheet`、`scrim`、`card`、`cardStroke`、`divider`、`accentFill`、`onAccentFill`、`accentText`、`selectedBg`、`onSelectedBg`、`chip`、`onChip`、`progressColor`、`viewerStage`、`viewerStageDark`、`viewerChrome`。
- 设置页底色 `settingsPage = CanvasBackground`（浅色 `#F5F5F5` / 深色 `#141414`），卡片 `Background2`（浅色 `#FFFFFF` / 深色 `#1F1F1F`）+ `Stroke2` 细边。
- 深色 matte 固定 `#141414`；遮罩 40% 黑（`0x66000000`）。

### 4.3 构件与 token

| 构件 | 说明 |
| --- | --- |
| `FluentCard` | Background2 + Stroke2 + 8dp 圆角，无落影 |
| `FluentSectionDivider` / `FluentDivider` | 1dp 分隔线，可选起始内缩 |
| `FluentIconWell` | 36dp 圆角方块品牌浅底图标井 |
| `FluentButtonSurface` | Filled / Tonal（Background1Selected）/ Outlined / Text（默认品牌前景） |
| `FluentIconAction` / `FluentFilledIconAction` | 48dp 圆图标动作、按压 Background1Pressed |
| `FluentToggleSurface` | 连通/分段选中表面 |
| `FluentToggleSwitch` / `FluentCheckbox` / `FluentRadioButton` | 由 Fluent tokens 绘制的开关/复选/单选 |
| `FluentRadioRow` | 56dp 整行单选列表行，尾部 radio，选中背景 `Background1Selected` |
| `FluentDialogListRow` | 52dp 对话框列表行，尾部 radio 或 chevron |
| `FluentMenuRow` | Fluent 菜单行（12/8 内距、Body1） |
| `FluentChoiceChip` | 自绘选择 chip（本地化语义） |
| `FluentSheetHandle` | 32×4dp 拖柄 |
| `rememberFluentAppBarTokens(background)` | 统一 AppBar 背景（默认 Background1；设置页传 CanvasBackground），大字号降级 |
| `fluentSoftShadow` | 14% 柔和阴影 |

`FluentTokens` 尺寸：

| 项 | 值 |
| --- | --- |
| 圆角 | 控件 4dp、卡片/图标井/面板 8dp |
| 触控 | 48dp（紧凑图标动作 40dp） |
| 按钮/芯片 | 36dp / 32dp（8dp 圆角） |
| 设置行 | 单行 56dp、双行 68dp，内距 16/12；卡片纵向外边距 8dp；分组标题上 20dp / 下 8dp |
| 单选行/对话框行 | 56dp / 52dp |
| 图标井 | 36dp，图标 20dp |
| 复选/单选 | 40dp 槽 + 20dp 视觉 |
| 图标井/菜单图标 | 20dp |
| 对话框 | 内距 24dp、间距 16dp、280–560dp |
| Snackbar | 8dp 圆角、12dp 边距 |
| 顶栏 | 56dp，文字起点 16dp |
| 面板 | 8dp 顶角、32×4dp 拖柄 |
| 悬浮底栏阴影 | 6dp |
| 大字号阈值 | 1.3x（降级字阶）、1.5x（多选副标题让位） |

### 4.4 字体（`buildFluentTypography`）

| Fluent token | 字号/字重 | 映射到的 M3 角色 |
| --- | --- | --- |
| `Display` 60/72/400 | → `displayLarge` |
| `LargeTitle` 34/44/400 | → `displayMedium` |
| `Title1` 24/32/700 | → `displaySmall`、`headlineLarge` |
| `Title2` 20/24/500 | → `headlineMedium` |
| `Title3` 18/24/500 | → `headlineSmall`、`titleLarge` |
| `Body1Strong` 16/24/600 | → `titleMedium` |
| `Body2Strong` 14/20/500 | → `titleSmall`、`labelLarge` |
| `Body1` 16/24/400 | → `bodyLarge` |
| `Body2` 14/20/400 | → `bodyMedium` |
| `Caption1` 13/16/400 | → `bodySmall` |
| `Caption1Strong` 13/16/500 | → `labelMedium` |
| `Caption2` 12/16/400 | → `labelSmall` |

### 4.5 设置页结构（Windows 11 风格）

- 页面底与设置顶栏/状态栏条为 `CanvasBackground`，普通页面顶栏仍是 `Background1`。
- 分组：`AppSettingsSection` 把标题放在卡片外（Body1Strong、16dp 左线、可选右侧当前值）；卡片 `FluentCard`。
- 行：`SettingsItemRow` 使用 `rememberFluentSettingsRowTokens`（Body1 标题 / 可选 Body1Strong / Caption1 摘要、16/12 内距、单行 56dp / 双行 68dp），导航与选择行带 20dp 中性 chevron，破坏性操作为 DangerForeground1 + `ArrowForward`，禁用文字用 `textDisabled`。
- 单选组：`FluentRadioRow`（56dp、尾部 radio、`Background1Selected` 背景）。外观页（皮肤/配色/深色模式）、查看页屏幕方向、安全页解锁方式、配色页品牌预设均使用它。
- 对话框：`FluentDialog` + 24dp 内距；列表行 `FluentDialogListRow`（52dp、24dp 键线）；动作按钮为品牌前景文字按钮，危险操作调用方传 `dangerText`。
- 底栏：`fluentFloatingBottomBar` 控制悬浮胶囊（品牌填充选中圆、1dp 边、柔和阴影）或停靠 `TabBar`。
- 日期/时间、滑块、下拉刷新保留 M3 宿主，由 Fluent 配色/指示器换肤。

## 5. 三套皮肤对照

| 维度 | M3E | M2 | Fluent |
| --- | --- | --- | --- |
| 根主题 | `MaterialExpressiveTheme` | `MaterialExpressiveTheme` → 嵌套 M2 `MaterialTheme` | `MaterialExpressiveTheme` → 嵌套 `FluentTheme` |
| 颜色生成 | `ThemeColorUtils` + monet | `Material2Palette`（23 预设 + monet + custom） | `FluentPalette`（8 预设 + custom，16 阶 ramp） |
| 存储字段 | `themeColorSource`、`customAccentHex`、`paletteStyleId` | `m2ThemeColorSource`、`m2CustomAccentHex` | `fluentThemeColorSource`、`fluentCustomAccentHex` |
| 字体 | `AppTypography` | `AppTypographyM2` | `AppTypographyFluent` |
| 动效 | `MotionScheme.expressive()` | `Material2MotionScheme`（150/250/300ms 标准缓动） | `MotionScheme.expressive()` |
| 圆角 | 默认 expressive | 4dp | 4dp 控件 / 8dp 卡片 |
| 设置卡片 | 大圆角 tonal 卡片 | 无卡片，扁平列表 | Canvas 底 + 外置标题 + 白卡 |
| 设置分组标题 | 卡片内 14sp 主色 | 卡片外 12sp 主色 | 卡片外 Body1Strong 中性色 |
| 设置行 | 56dp | 56/72dp，87/60% 文字 | 56/68dp，16/12 内距，尾随 chevron |
| 底栏 | 悬浮胶囊 / 停靠 | 停靠 | 悬浮胶囊 / 停靠 `TabBar` |
| 对话框 | M3 `AlertDialog` | 最大 310dp、4dp 圆角 | `FluentDialog`、8dp 圆角、动作按钮 FlowRow |
| 面板 | M3 `ModalBottomSheet` | 32% 黑遮罩、4dp 顶角 | 40% 黑遮罩、8dp 顶角、Fluent 拖柄 |
| 菜单 | M3 Expressive | 14sp MD2 菜单 | Fluent 菜单行 |
| 顶栏 | `LargeTopAppBar` 等 | 56dp 自绘 | `FluentAppBar`（设置页 Large + Canvas 底） |
| 自定义强调 | `customAccentHex` | `m2CustomAccentHex` | `fluentCustomAccentHex` |

## 6. 三套皮肤相关的关键文件

| 文件 | M3E | M2 | Fluent |
| --- | --- | --- | --- |
| `ui/NextTheme.kt` | 默认分支 | 嵌套 M2 + 动效 | 嵌套 `FluentTheme` |
| `ui/settings/ThemeManager.kt` | 颜色源、调色风格、外观字段 | `m2*` 字段 | `fluent*` 字段 |
| `ui/settings/ThemeColorUtils.kt` | 预设/配色风格 | — | — |
| `ui/settings/M2ThemePresets.kt` | — | 23 预设 | — |
| `ui/settings/FluentThemePresets.kt` | — | — | 8 预设 |
| `ui/settings/AppearancePages.kt` | 网格选色 | 列表选色 | 单选列表选色 |
| `ui/settings/SettingsComponents.kt` | 卡片 + 分组内标题 | 扁平列表 | Canvas + 外置标题 + 白卡 |
| `ui/AppControls.kt`、`AppInputs.kt`、`AppFeedback.kt`、`AppSheet.kt`、`AppAlertDialog.kt`、`ExpressiveMenus.kt` | 默认分支 | M2 分支 | Fluent 分支 |
| `ui/GalleryChrome.kt`、`SelectionTopBar.kt` | 默认分支 | M2 分支 | Fluent 分支 |
| `ui/SystemBars.kt` | — | M2 对话框系统栏 | Fluent 对话框系统栏 |
| `ui/SettingsScreen.kt`、`ui/SecurityScreens.kt` | 默认分支 | M2 分支 | Fluent 分支 |

## 7. 维护

- 改配色/角色：先改 `FluentPalette.kt` / `Material2Palette.kt`，跑 `FluentPaletteTest` / `ThemeContrastTest` / `Material2SkinTest`。
- 改尺寸：改 `FluentTokens` / `M2Tokens`，同步 `FluentWrappersTest` 等断言。
- 新增分叉：只写在集中包装层；`docs/widget-wrapper-matrix.md` 同步登记。
- 新增皮肤：按 `docs/adding-a-skin.md`。
