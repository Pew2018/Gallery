# 新增 UI 皮肤指导

本文件说明 Gallery 的界面分层、现有皮肤如何接入，以及新增一套 UI 皮肤需要改哪些地方、守哪些规则。读完应能独立完成一套新皮肤，并知道每个控件该在哪一层处理。

## 1. 界面分层

```
业务屏幕（ui/*.kt、ui/settings/*.kt、ui/editor/*.kt）
   │  只调用包装层的 App* / *Sheet / *Dialog / 设置组件；不写 ThemeStyle 判断
   ▼
集中包装层（ui/AppControls.kt、AppInputs.kt、AppFeedback.kt、AppSheet.kt、AppAlertDialog.kt、
            ExpressiveMenus.kt、GalleryChrome.kt、SelectionTopBar.kt、settings/SettingsComponents.kt）
   │  按 LocalThemeStyle.current 分三路：M2 → Fluent → else 逻辑（M3E 原路径）
   ▼
皮肤实现（M2：Material2Skin/Palette/Motion/M2Components/…；Fluent：FluentSkin/Palette/FluentComponents/…）
   │  提供配色、角色、token、构件
   ▼
主题根（ui/NextTheme.kt）
   ├─ MaterialExpressiveTheme(colorScheme, motionScheme, typography)
   └─ 皮肤自己的嵌套主题（Material2Theme / FluentThemeHost）
```

核心约定：

1. **默认皮肤路径不得改动。** `ThemeStyle.Material3Expressive` 的 `else` 分支保持原 M3 调用；新皮肤只能新增分支，不能改 M3E 的组件、尺寸、颜色。
2. **业务屏幕不写风格判断、不直接引三方组件。** 只有集中包装层和 `docs/ui-inventory.md` 第 8 节登记过的页面（设置、安全、查看器、编辑器、网格表头等因结构差异而有页面级分叉）可以读 `LocalThemeStyle`。
3. **页面读 `MaterialTheme.colorScheme` 自动跟随。** 皮肤需要把配色桥接成 M3 `ColorScheme` 角色；自绘 chrome/查看器再读皮肤自己的 `Roles`。
4. **一个皮肤一套独立存储字段**，互不覆盖，并随外观备份导出/恢复。

## 2. 接入一个新皮肤要改的文件

按依赖顺序：

| 步骤 | 文件 | 做什么 |
| --- | --- | --- |
| 1 | `ui/settings/ThemeManager.kt` | `ThemeStyle` 枚举加 `MySkin`；`ThemeManager` 的 `themeStyle` 映射（`m3e`/`m2`/`fluent` 之后加新值）；新增专属颜色源、自定义 HEX、开关字段 |
| 2 | `userdata/AppSettingsStore.kt` | 新字段读写与 `normalized()` 兜底（旧字段不动） |
| 3 | `backup/SettingsTransfer.kt`、`backup/UserTransfer.kt` | 外观备份导出/导入新字段；旧备份缺字段时回落默认值；不认识的 `themeStyle` 字符串回落 `m3e` |
| 4 | `ui/settings/MySkinThemePresets.kt`（新文件） | 配色预设列表 + `MySkinColorUtils`（默认源、校验、`seedArgbFor`） |
| 5 | `ui/MySkinPalette.kt`（新文件） | 生成配色：`MySkinThemePalette(aliasTokens/palette, scheme: ColorScheme, roles: MySkinRoles, typography)`；纯函数，配 JVM 单测 |
| 6 | `ui/MySkinSkin.kt`（新文件） | `LocalMySkinRoles`、`MySkinTokens`、`MySkinThemeHost`、`rememberMySkinThemePalette`、`rememberMySkinPreviewPalette` |
| 7 | `ui/MySkinComponents.kt`（新文件） | token 驱动的构件：按钮表面、图标动作、开关、复选、单选、卡片、分隔线、选择 chip、面板拖柄、顶栏 token 等 |
| 8 | `ui/NextTheme.kt` | `ThemeStyle.MySkin` 分支：生成调色板、指定字体、动效、嵌套主题；`rememberAppColorScheme` 也要返回新皮肤的 `ColorScheme`（供独立 Activity/视图使用） |
| 9 | 包装层文件 | 每个 `App*` 加 `if (LocalThemeStyle.current == ThemeStyle.MySkin) { MySkinXxx(...); return }` 分支，位置在 M2 分支之后、`else`（M3E）之前 |
| 10 | `ui/settings/SettingsComponents.kt` | 设置页顶栏、卡片/分组、设置行、对话框、切换行、颜色编辑的 `MySkin` 分支 |
| 11 | `ui/settings/AppearancePages.kt` | 外观页与配色页的 `MySkin` 布局（选项列表/网格/色板/自定义 HEX） |
| 12 | `ui/SettingsScreen.kt`、`SecurityScreens.kt` | 设置首页、浏览、查看、数据、安全页的结构分支（若与现有结构差异大） |
| 13 | `ui/GalleryChrome.kt`、`SelectionTopBar.kt`、`AppSheet.kt`、`AppAlertDialog.kt`、`SystemBars.kt` | 底栏形态、多选顶栏、底部面板、对话框、系统栏 |
| 14 | 页面级分叉（按需） | 查看器 chrome/详情、编辑器工具栏、颜色面板、滑块、日期选择器、照片配置卡片、网格表头/日期胶囊、收藏页签、解锁页 |
| 15 | `ui/FontTier.kt` / 字体 | 若皮肤有自己的字阶，提供 `AppTypographyMySkin`；大字号阈值与降级规则 |
| 16 | 测试 | `MySkinPaletteTest`（对比度/角色）、`MySkinWrappersTest`（尺寸/token）、`MySkinThemePresetsTest`、备份字段测试 |
| 17 | 文档 | `docs/skin-inventory.md`、`docs/widget-wrapper-matrix.md`、`docs/project.md`、`AGENT.md` 第 10 条补新皮肤 |

## 3. 皮肤需要提供的四样东西

### 3.1 配色与角色

- **调色板**：颜色源 → 一组品牌/强调色与中性表面。M2 是单一强调色 + 固定 MD2 表面；Fluent 是 16 阶品牌 ramp + Fluent 默认中性/状态色。
- **M3 桥接**：把皮肤色填进 `ColorScheme` 的 `primary/onPrimary/primaryContainer/…/surface*/outline*/error*/inverse*`，让仍读 `MaterialTheme.colorScheme` 的页面自动跟随。必须检查所有前景/背景角色达到可读对比度（正文 ≥ 4.5:1，次要 ≥ 3:1）。
- **`Roles` 数据类**：给自绘 chrome 用的语义色，命名与现有对齐，至少包含：
  - 顶栏/系统栏：`topBar`、`onTopBar`、`onTopBarSecondary`、`statusBar`、`settingsTopBar`、`settingsStatusBar`
  - 文字：`textSecondary`、`textDisabled`、`dangerText`
  - 底栏/导航：`bottomBar`、`onBottomBar`、`onBottomBarSelected`、`indicator`
  - 表面/线：`card`、`cardStroke`、`divider`、`sheet`、`scrim`、`settingsPage`
  - 品牌/选中：`accentFill`、`onAccentFill`、`accentText`、`selectedBg`、`onSelectedBg`、`chip`、`onChip`、`progressColor`
  - 查看器：`viewerStage`、`viewerStageDark`、`viewerChrome`
- **来源**：亮/暗两套都必须计算；系统深浅色切换会重建 Activity，不要在 `configChanges` 拦截 `uiMode`。

### 3.2 字体（`Typography`）

把皮肤字阶映射到 M3 `Typography` 的 15 个角色名（页面读 `MaterialTheme.typography.*`）。写明：

- 哪些角色会映射到同一字号（M2/Fluent 都有塌缩，这是已知现象）；
- 大字号（系统 fontScale）的降级阈值，如 Fluent `FluentTokens.LargeFontScale = 1.3f`、`StackedFontScale = 1.5f`；
- 中文/拉丁字距是否不同（M2 用 `CJK 0.4sp / 拉丁 1.25sp`）。

### 3.3 尺寸 token（`MySkinTokens`）

集中所有尺寸、圆角、透明度和间距，业务代码不写死：

- 形状族（控件圆角 / 卡片圆角 / 面板顶角）
- 触控目标、图标按钮尺寸
- 按钮/芯片高度、内边距
- 设置行高（单行/双行）、内边距、卡片外边距、分组标题间距
- 对话框宽高范围、内边距、间距、动作按钮内边距
- 面板拖柄、面板标题栏高度
- 菜单行高/内边距
- 顶栏高度、标题起始缩进
- 复选框/单选视觉尺寸与槽位
- 阴影透明度/层级

### 3.4 构件（`MySkinComponents.kt`）

最小集合：

| 构件 | 必须支持的状态 |
| --- | --- |
| 按钮表面 | Filled / Tonal / Outlined / Text，按压、禁用、启用 |
| 图标动作 / 填充图标按钮 | 禁用、按压背景、触控尺寸 |
| 开关、复选框、单选按钮 | 开/关、禁用、行内静态视觉（`onCheckedChange = null`） |
| 卡片、分隔线、图标井 | 卡片边、分隔线起点内缩、图标井尺寸 |
| 选择 chip | 选中/未选中/禁用，本地化语义 |
| 菜单行 | 选中标记、禁用、破坏性颜色 |
| 顶栏 token | 背景色（可传入页面底色）、大字号标题降级 |
| 面板拖柄、Snackbar 圆角 | 形状 token |
| 单选列表行 / 对话框列表行 | 若新皮肤用列表式选择 |

## 4. 控件逐项映射规则

| 控件 | 规则 / 注意点 |
| --- | --- |
| 按钮 | 只暴露四种语义（Filled、Tonal、Outlined、Text）。新皮肤若要「标准按钮」用 Outlined/中性填充表达；破坏性操作通过文字颜色（`dangerText`）或调用方 `contentColor` 覆盖，不新增按钮种类 |
| 图标按钮 | 保持 48dp 触控；紧凑场景用 `IconActionCompact = 40dp`。颜色由 `LocalContentColor` 注入 |
| 开关/复选/单选 | 行内由整行负责点击（`onCheckedChange = null` 的静态视觉），避免双可点节点；新皮肤控件自带水波纹时只保留外层一个 |
| 文本输入 | `AppOutlinedTextField` 的 M3E/M2 分支用 composable 槽（`label`/`placeholder`/`supportingText`），Fluent 分支用字符串参数（`fluentLabel` 等），新皮肤若库只接受字符串，同样加 `mySkinLabel` 等参数，并在 `resolveXxxFieldCopy` 纯函数里处理错误/辅助行的互斥 |
| 对话框 | `AppAlertDialog` 统一外壳，标题/正文/按钮由三套皮肤各自设 `LocalContentColor`/`LocalTextStyle`；动作按钮右对齐，危险文字用 `dangerText`。按钮文案不写死语言 |
| 底部面板 | M3 宿主保留（返回/IME/insets/预测返回）；只换容器色、顶角、遮罩、拖柄 |
| 菜单 | 菜单项由 `Expressive*Item` 提供，颜色/行高/圆角按皮肤 token；可勾选项的勾选标记颜色对齐品牌 |
| 下拉/选择类菜单 | 图标 + 文字 + 选中标记；禁用态用 `textDisabled` 而不是乘 alpha |
| Chip | 选中态不能只靠颜色：加对勾或等价标记（可访问性 D052） |
| 滑块 | 若皮肤库缺滑块，保留 M3 宿主并传皮肤颜色（`AppSlider` 参数），不要重写手势 |
| 下拉刷新 | 同上：M3 宿主 + 皮肤指示器颜色/容器色 |
| 日期/时间选择器 | 同上；M2 有独立 `M2WheelPicker`/日历步骤，新皮肤可按需做或不处理 |
| 顶栏 | 状态栏条颜色与顶栏同色（设置页用页面底色）；标题单行省略；大字号降级规则同 Fluent |
| 底栏 | 形态（悬浮胶囊 / 停靠）由皮肤自己的开关字段控制；底栏项目 2–4 个，搜索固定最右 |
| 多选顶栏 | 结构统一，颜色/按钮尺寸按皮肤 |
| 查看器 chrome | 用皮肤 `Roles.viewerStage/viewerChrome/viewerStageDark`；亮色主题下选深色 matte 时切到深色皮肤调色板 |
| 编辑器 | 工具选择（`AppButtonGroup`/`AppToggleButton`）、颜色面板（`BrushColorSheet`）、滑块（`FlatSlider`/`AppSlider`）按包装层映射 |
| 设置行 | 标题/摘要两行结构；导航/选择行带尾随 chevron；破坏性操作危险色；禁用 `textDisabled`；行内分隔线按图标位置内缩 |
| 设置分组 | 新皮肤自己决定标题在卡片内还是卡片外，但同一皮肤所有设置页（含安全页）必须一致 |
| 单选组 | 同一皮肤只有一种行式单选（`XxxRadioRow`），尾部放置皮肤自己的 radio，选中背景用 `selectedBg` |
| 对话框列表 | 行高 ≥ 48dp、文本对齐对话框 24dp 键线，尾部 radio（单选）或 chevron（动作） |
| 设置页配色页 | 颜色源列表 + 自定义 HEX 行（带色点/校验）；颜色源数量由皮肤预设文件决定 |

## 5. 新增皮肤的推荐步骤

1. **定形状与色板**：列出圆角、表面层级（页面底/卡片/浮层）、一个或两个强调色、中性文字层级；确保前景/背景对比度达标。
2. **写 `MySkinPalette.kt`**：纯函数生成 `Colors`/`AliasTokens`/`ColorScheme`/`Roles`/`Typography`。先用 `MySkinPaletteTest` 守住：所有预设 × 亮暗 × 所有角色对比度、表面阶梯方向、字阶映射。
3. **写 `MySkinThemePresets.kt` + `ThemeManager` 字段**：独立字段（`mySkinThemeColorSource`、`mySkinCustomAccentHex`、开关字段）；确认切换皮肤不改写 M3E/M2/Fluent 字段。补 `AppSettingsTest` 与 `UserTransferTest`。
4. **接主题**：`NextTheme` 加分支、嵌套 `MySkinThemeHost`；系统栏图标按 `roles.statusBar` 亮度设置；窗口底用桥接后的 `colorScheme.surface`。
5. **按包装层顺序实现控件**：`AppControls` → `AppInputs` → `AppFeedback` → `AppAlertDialog` → `AppSheet` → `ExpressiveMenus` → `GalleryChrome` → `SelectionTopBar` → `SettingsComponents`。每完成一个跑一次 `./gradlew :next:testDebugUnitTest`。
6. **设置页**：`AppSettingsSection` 风格（标题在卡片外/内）、`SettingsItemRow` token、`FluentRadioRow` 同类单选行、`FluentDialogListRow` 同类对话框行；`SettingsScreen` 各页与 `SecurityScreens` 用新分组组件；`AppearancePages` 加皮肤分支。
7. **页面级结构差异**：查看器、编辑器、网格、收藏页签等读 `LocalThemeStyle` 的地方补 `MySkin` 分支（只改形态，不改逻辑）。
8. **验证**：三套皮肤各自亮/暗 × 预设/自定义/默认逐页走查：设置首页、外观、配色、浏览、查看、安全、数据、对话框、菜单、底栏、多选、查看器、编辑器。
9. **文档**：`docs/skin-inventory.md` 增章、`docs/widget-wrapper-matrix.md` 每张表加一列、`docs/project.md` 加皮肤行为段、`AGENT.md` 第 10 条加路径约束、`README.md` 加用户说明。

## 6. 容易踩的坑

- **在业务屏幕里判断皮肤**：违反分层。先在包装层找对应组件；确实缺就在包装层新增组件或给现有组件加参数。
- **改动 M3E 的 `else` 分支**：默认皮肤是验收基线，只能新增分支。
- **在 M3 桥接的 `onSurface/outlineVariant` 上再乘 alpha**：这些色已经预合成，再乘会变灰；用皮肤 `textSecondary/textDisabled`。
- **深色下用 `onSurface`（白色）当遮罩**：M2 就因此固定 32% 黑；遮罩永远是黑色透明度。
- **禁用态用 alpha 乘控件**：Fluent 用 `ForegroundDisable1`；新皮肤用各自 token。
- **选中态只靠颜色**：必须有对勾/radio/下划线等二义标记（D052）。
- **把 `configChanges` 加上 `uiMode`**：系统深浅色切换必须重建 Activity，才能同步语言包装、平台主题与对话框。
- **给旧备份降级**：旧版本不认识新皮肤的 `themeStyle`，导入应校验并回落 `m3e`，不要崩溃。
- **在 Fluent 分支用 `FluentTheme` 全局单例**：必须通过 `FluentTheme(aliasTokens, themeMode)` 显式传参，不调单例的 `update*`。
- **写死尺寸/字号**：加进 `XxxTokens` 并配测；顶栏高度与字号联动（大字降级）。
- **文本在对话框/按钮里被 `LocalContentColor` 覆盖**：包装层要显式给标题/正文/按钮各自的 `LocalContentColor`/`LocalTextStyle`，危险按钮用 `dangerText` 覆盖品牌前景。
- **漏掉页面级结构动作**：例如安全页清除凭据、设置页清除缓存等破坏性操作需要 `dangerText` 与尾随箭头；不要只改行文字颜色。

## 7. 验收清单

- [ ] `ThemeStyle` 新值在 `NextTheme`、`ThemeManager`、`AppSettingsStore`、`SettingsTransfer` 全链路接通；旧备份回落默认。
- [ ] 新皮肤颜色/自定义 HEX/开关字段独立存储、互不覆盖。
- [ ] `MySkinPaletteTest` 通过；`./gradlew :next:testDebugUnitTest` 全绿。
- [ ] 所有 `App*` 包装组件有新皮肤分支，且 M3E/M2/Fluent 分支未回归。
- [ ] 设置页各分区分组标题位置一致、行高一致、导航行有 chevron、危险操作有危险色。
- [ ] 对话框/菜单/面板/底栏/顶栏/多选/查看器/编辑器逐页走查。
- [ ] 大字号（1.3x/1.5x）下顶栏、设置行、对话框不裁切。
- [ ] 5 份文档同步更新。
