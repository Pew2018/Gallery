# AGENT.md

在本仓库工作的说明。人也可以读。

默认工作分支是 `rewrite/material3`（`main` 与它同源，合并后两者指到同一提交）。应用已经能用。接下来只做界面精修和新功能。先读 `docs/project.md`，那里是当前行为、分层和存储位置。

## 1. 范围

- 改界面、加功能、修这两类工作带出来的缺陷。
- 行为以 `next/` 里的代码和 `docs/project.md` 为准。
- `README.md` 只给用户。只用英语，不写构建、分支、包结构，也不要把产品写成别的名字。用户看到的名字是 Gallery。
- 不合并到 `main`，不推远程，除非用户在当次任务里明确要求。
- 不 force push `main` 或 `rewrite/material3`。
- 阶段计划、验收记录、交接说明不进仓库；做完的工作留在 git 历史里。

## 2. 改代码时守住的规则

1. **路径是主键。** 新的表、缓存、内存集合都用规范化绝对路径做键。
2. **快照不可变，界面只读。** 扫描只能由 `MediaRepository` 发起。界面不许直接查 MediaStore 或遍历磁盘。
3. **用户表不参与扫描结果。** 刷新不能把置顶、排序、隐藏、排除、收藏冲掉。
4. **写文件走 `applyChange`。** 不要在界面里直接改磁盘再另补一份列表。
5. **先纯函数，后界面。** 排序、过滤、分组、路径、锁到期、手势数值写成不依赖 Android 的函数，并配 JVM 单测。
6. **存储键和备份 `format` 字符串不要改名。** 改了，用户已经导出的文件和已经写在磁盘上的表就读不回来。做不到就停下来说明，不要另开一条数据路径，也不要改测试去迁就。
7. **回收站根目录保持** `Android/media/org.fossify.gallery.next/recycle`。不要改成运行时包名。
8. **不读、不写 `gallery.db`。**
9. **不引入 Room。** 不依赖 `org.fossify:commons`。不把尚未使用的裁剪库、滤镜库加进来。
10. **界面默认用 Material 3 组件（M3E）**，主题走现有的 `ThemeManager`。可选皮肤有三套：默认 `ThemeStyle.M3E` 的路径不得改动；Material 2 与 Fluent 分叉只许写在集中包装层里，业务屏幕不写风格判断、不直接引 `androidx.compose.material` 或 `com.microsoft.fluentui` 组件。M2 分叉只许写在集中包装层（`ui/Material2Skin.kt`、`ui/Material2Palette.kt`、`ui/Material2Motion.kt`、`ui/SystemBars.kt`、`ui/settings/M2ThemePresets.kt`、`ui/AppControls.kt`、`ui/AppInputs.kt`、`ui/AppFeedback.kt`、`ui/AppSheet.kt`、`ui/AppAlertDialog.kt`、`ui/ExpressiveMenus.kt`、`ui/M2Components.kt`、`ui/GalleryChrome.kt`、`ui/SelectionTopBar.kt`、`ui/settings/SettingsComponents.kt` 等）里，业务屏幕不写风格判断、不直接引 `androidx.compose.material` 组件；MD2 取值统一走 `M2Tokens`（强调 87/60/38%、菜单 14sp、4dp 圆角、56dp 顶栏、48dp 行高、遮罩 32% 黑）；M2 配色由 `Material2Palette.kt` 按 M2 经典预设/自定义/系统壁纸独立生成（单一强调色，`tertiary` 及容器一律别名到该强调色，不新增第三色相；亮色白字填充、深色 200 调亮填充配深字；M2 子树关闭抬升叠加，表面用调色板最终色），M2 预设色表在 `ui/settings/M2ThemePresets.kt`、独立存于 `m2ThemeColorSource`，不得直接把 M3 `ColorScheme` 当 MD2 配色复用；M2 层内 M3 `LocalContentColor` 必须用 87% 高强调墨色（不要用纯 `onSurface`），也不得对已预合成的 M3 桥接 `onSurface/onSurfaceVariant/outlineVariant` 再乘 alpha；系统深浅色切换不得在 `configChanges` 拦截 `uiMode`；M2 动效由 `Material2Motion.kt` 提供 MD2 时长/标准缓动，M3E 仍固定 `MotionScheme.expressive()`；M2 弹窗尺寸/间距/按钮规格统一走 `M2Tokens.Dialog*`（与 TiebaLite 的 MD2 Dialog 一致）。Fluent 分叉只许写在 `ui/FluentPalette.kt`、`ui/FluentSkin.kt`、`ui/FluentComponents.kt`、`ui/settings/FluentThemePresets.kt` 和上述包装层文件里；Fluent UI v2（`com.microsoft.fluentui:FluentUIAndroid:0.3.17`，MIT）只换品牌 ramp（`GalleryAliasTokens` 的 16 阶 `brandColor`，浅色 Color80 白字 ≥4.5:1、深色 Color100 主填充），中性/状态色用 Fluent 默认 `AliasTokens`，M3 `ColorScheme` 由 `ui/FluentPalette.kt` 桥接；`NextTheme` 保留 `MaterialExpressiveTheme` 根并嵌套 `FluentTheme(aliasTokens, themeMode)`，始终显式传参，不调全局 `FluentTheme` 单例的 `update*`；Fluent 配色只有 8 个品牌预设 + 自定义 HEX，独立存 `fluentThemeColorSource` 与 `fluentCustomAccentHex`（无系统壁纸源），M3E/M2 原字段不得改写；三套皮肤的自定义 HEX 分别存 `customAccentHex`/`m2CustomAccentHex`/`fluentCustomAccentHex`，切换皮肤、编辑自定义色或导出/恢复外观备份时互不覆盖；Fluent 下隐藏 M3E 的“配色风格”卡片；Fluent 底栏开关独立存 `fluentFloatingBottomBar`，与 M3E 的 `floatingBottomBar` 分开控制，外观备份同时导出两者（旧备份缺 Fluent 字段时回落默认开）；顶栏纯文本标题走 Fluent `AppBar`（`ui/FluentComponents.kt` 的 `rememberFluentAppBarTokens` 统一 Background1 背景并适配大字号的标题/副标题字阶，`textPadding` 起始缩进用 `FluentTokens.TopBarTextStart` 保持 16dp，可选 `background` 参数供设置页传入 CanvasBackground），无纯文本标题时用 Fluent token 自绘条；`AppChoiceChip` 用 `FluentChoiceChip` 自绘（不直接用会 `clearAndSetSemantics` 写死英文文案和丢点击语义的 Fluent BasicChip）；Fluent 库组件自带英文无障碍文案时必须用本地化参数或自绘组件覆盖（TabBar `accessibilityDescription`、输入框 label/hint/errorString 等），新增 Fluent 组件前先核对语义；Fluent 缺 Slider/下拉刷新/日期选择器/独立 IconButton 且 BottomSheet 非模态，保留现有 M3 宿主并用 Fluent token 换肤，不为“全换 Fluent 组件”重构业务屏幕。Fluent 形状/表面统一：卡片与图标井 8dp（`FluentTokens.CardCorner`/`IconWellCorner`），按钮/输入/复选 4dp；设置页（Fluent）走 Windows 11 结构：页面底为 CanvasBackground（`FluentRoles.settingsPage`，顶栏/状态栏条同色），卡片用 `FluentCard`（Background2 + Stroke2 细边、无落影，不用 BasicCard 的抬升阴影），分组标题在卡片外、由 `AppSettingsSection` 统一（Body1Strong 16dp 左线、可选右侧当前值）；设置数据行用 `rememberFluentSettingsRowTokens`（Body1 标题 + Caption1 摘要、16/12 padding、单行 56dp / 双行 68dp），导航/选择行统一尾部 20dp 中性 chevron，破坏性行用 DangerForeground1，禁用文字用 ForegroundDisable1（`FluentRoles.textDisabled`，不用 alpha 乘）；单选组统一 `FluentRadioRow`（56dp 行 + 尾部 radio + Background1Selected 高亮），对话框列表统一 `FluentDialogListRow`（52dp、24dp 键线、尾部 radio 或 chevron），工具栏/对话框文字按钮默认品牌色；复选框/单选框统一 40dp 槽位 + 20dp token 视觉（`FluentCheckbox`/`FluentRadioButton`），行内由行负责点击；悬浮底栏/日期胶囊等浮层用 `fluentSoftShadow`（14% 透明），不要直接 `Modifier.shadow` 默认黑；收藏页文件/文件夹切换用带文字标签和 2dp 品牌下划线的 Fluent tabs，照片配置编辑的 Fluent 版用卡片表单与选中后展开的保护开关。不要另做第四套皮肤、自绘对话框或选中态，也不要覆盖已完善的多选、导航、网格、拖动条和索引入口；新增或修改皮肤时同步 `docs/skin-inventory.md`、`docs/widget-wrapper-matrix.md`、`docs/ui-inventory.md`，完整流程见 `docs/adding-a-skin.md`。
11. **一个功能一条路径。** 复制、移动、删除、编辑已有入口。新功能接在现有屏幕和 `MediaChange` 上，不要平行再做一套。
12. **文案进翻译表**，见第 4 节。不要在 Kotlin 里写死一种语言的句子。

产品上已经拿掉、不要顺手加回来的：幻灯片、编辑器滤镜、自选封面、打开系统相机、动态「相机」快捷方式、会改变扫描结果的第二套加载优先级。代码还留着的位置记在 `docs/removed-code.md`，先不删。

## 3. 构建与验证

本地需要 JDK 17，以及 `platforms;android-37.1`。SDK 不够时说明本地编不了，不要为了一次改动去改 `compileSdk`。

```bash
./gradlew :next:testDebugUnitTest --stacktrace
```

改了界面或存储之后跑这条。纯函数改动补单测，默认放 JVM，不碰 Android 框架。需要 Robolectric 或 instrumentation 时先说明理由。

arm64 release：

```bash
./gradlew :next:assembleRelease -PABI_SPLITS=true -PABI_TARGET=arm64-v8a --stacktrace
```

版本在根目录 `gradle.properties`：`APP_ID`、`VERSION_CODE`、`VERSION_NAME`。不要为了一次界面改动去改它们。`gradle.properties` 里的 `-Xmx8192m` 不要改。

## 4. 文案

`tools/i18n/translations.tsv` 是唯一数据源。一行一条：`key / module / zh / en / zhTW / vi / ru / fa / ar / az / bn / bqi`。`tools/i18n/build.py` 生成全部 `strings.xml`。直接改 `strings.xml` 会被下次生成覆盖。

```bash
python3 tools/i18n/build.py
./gradlew :next:testDebugUnitTest
```

- 新 key 用小写蛇形名，10 个语言列都要填。`build.py` 会拒绝缺列。
- 数量文案用 `<plurals>`，调用 `pluralStringResource`。现有的是 `album_media_count`、`album_prop_count`、`photo_source_count`、`action_delete_confirm_message`、`action_delete_permanent_message`、`action_delete_permanent_warning`、`security_unlock_locked`。新增时在 `build.py` 的 `PLURAL_FORMS` 里加上。
- 占位符只用带序号的形式（`%1$s`、`%1$d`），各语言数量和顺序与中文一致。TSV 里写原文，不写 XML 转义，不写 HTML。
- 默认 `values/` 是简体中文。不要再建 `values-zh-rCN`。
- 每个 Activity 在 `attachBaseContext` 里调用 `wrapAppLanguage`。漏了，那一页会停在系统语言。
- 布局用 `start` / `end`。没有 AutoMirrored 的图标按 `LocalLayoutDirection` 换方向。
- `StringResourceCoverageTest` 守 key 对齐、占位符和复数 `other`。

## 5. 文档

| 文件 | 写什么 |
| --- | --- |
| `README.md` | 给用户。英语。不写工程 |
| `docs/project.md` | 当前行为、分层、存储。行为或存储变了就改这里 |
| `docs/removed-code.md` | 界面已拿掉、实现还留着的功能和代码位置。清掉一处或又发现一处就改这里 |
| `docs/file-inventory.md` | 仓库与 `next/` 的工程文件清单。增删改源文件/资源/测试时同步 |
| `docs/ui-inventory.md` | UI 屏幕、弹层、工具栏、组件清单与页面级皮肤分叉登记 |
| `docs/skin-inventory.md` | 三套皮肤的配色、字体、动效、token、结构与对照 |
| `docs/widget-wrapper-matrix.md` | 业务屏幕包装组件 → 三套皮肤映射与新增组件检查表 |
| `docs/adding-a-skin.md` | 新增 UI 皮肤的完整指导 |
| `AGENT.md` | 本文件。规则变了才改 |

不新增阶段表、决策流水或交接记录。过程留在 git 历史里。
