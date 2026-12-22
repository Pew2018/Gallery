# 工程介绍

Gallery 是 Android 相册。用户看到的名字是 Gallery。浏览、整理、编辑都在本机完成。

源码在 `next/`，只有这一个模块。Kotlin 包和正式安装包 id 都是 `org.fossify.gallery.next`，版本 `1.0.0`。debug 在包名后面加 `.debug`，便于和正式包并排安装。许可是 GPL-3.0（`LICENSE`）。

当前工作是界面精修和新功能。行为以现在的代码为准。

## 代码布局

```
next/
  src/main/java/org/fossify/gallery/next/
  src/main/res/
  src/test/java/org/fossify/gallery/next/
```

| 包 | 职责 |
| --- | --- |
| `access` | 把系统授权映射成 `AccessSnapshot`。只有这里解析权限字符串 |
| `index` | `MediaItem`、`Folder`、`IndexSnapshot`、路径规范化、`.nomedia` |
| `media` | MediaStore 查询、mime → `MediaKind` |
| `files` | 直读文件系统、写操作、回收站、EXIF 时间 |
| `userdata` | 用户表与 DataStore：置顶、排序、隐藏、排除、收藏、照片配置、主题与语言 |
| `browse` | 排序、过滤、分组、搜索、选择模型。纯函数，不查磁盘 |
| `viewer` | 查看器会话、解码、手势数值、详情 |
| `security` | 六把锁、本进程内的解锁 |
| `system` | 外部意图、文件夹小部件 |
| `backup` | 按类别导入导出、诊断包、语言包装 |
| `editor` | 裁剪、绘制、位图变换 |
| `ui` | Compose 界面。编辑页在 `ui/editor`，设置子页在 `ui/settings` |

界面只订阅快照，只调用 `refresh()` 和 `MediaRepository.applyChange`。不直接查 MediaStore，不自己遍历磁盘，不自己解析权限字符串。

## 运行时

```
ui
  ↓ 读快照，调用 refresh / applyChange
MediaRepository
  ↓
MediaStore · 文件系统          用户表 · DataStore
  ↑
AccessSnapshot
```

1. 授权变成 `AccessSnapshot(level, canReadMediaLocation)`。`AccessLevel` 是 `None`、`Partial`、`Media`、`AllFiles`。`None` / `Partial` 发布一份空的、但是 `complete` 的快照。
2. `Media` 只读 MediaStore 里的图片和视频。`AllFiles` 再遍历文件系统，按规范化路径合并。两边都有时保留 MediaStore 的 id、mime 和拍摄时间，并标 `underNomedia`。
3. 一次只跑一个扫描。`generation` 递增；被新一次 `refresh()` 取代但仍跑完的这一趟不丢弃，先作为可见底稿发布，等随后补跑的那一趟完成再替换（`cancel()` 和写操作补丁清掉运行槽位，它们的迟到结果仍丢弃）。上一份 `complete` 快照会留到新的完成。冷启动先读磁盘上的上一份，再用 MediaStore 增量查询（`DATE_ADDED` 不早于缓存 `scannedAt` 前 2 秒，图片/视频各最多 200 条）把缓存之后新增的图片和视频临时叠上去，不等通知也不等全量扫描，然后才后台全量扫描。缓存的授权高于当前授权时不用那份缓存。媒体库通知到的新图片和新视频同样按路径临时叠到当前已发布的快照上：代次不变，不写入快照缓存。随后完成且代次仍有效的扫描若已包含该路径，用扫描行替换；若这轮扫描是在捕获之后查询的且仍没有该路径，则去掉临时行。扫描进行中到达的媒体库变更通知不额外排下一趟（正在跑的这趟之后会查 MediaStore）；只有在它发布后仍有临时行不在底稿里时才补跑一趟。带 `.nomedia`、媒体库不收录的文件仍要等目录走完。
4. 写操作走 `applyChange` → 改磁盘 → `patchSnapshot` 修补内存 → 写快照缓存。路径变化同时改用户表、收藏和照片配置。不为一次删除再跑全量扫描。临时补入的行不写入这次缓存；被这次补丁删掉或移走的临时路径从内存中去掉，其余临时行继续叠在新底稿上。
5. 排序、过滤、分组、搜索、锁都发生在快照读出来之后。它们不写进扫描结果。

主键是规范化绝对路径：折叠 `.` 和 `..`，合并重复斜杠，去掉尾部斜杠（根目录除外）。同一份快照里一个路径只出现一次。

`.nomedia`：任一祖先目录含这个文件，则 `underNomedia = true`，只在 `AllFiles` 时进入快照。跳过 `Android/data` 和 `Android/obb`。文件系统来源还有扩展名白名单，名单在 `files/ExtensionWhitelist.kt`。

## 用户能做什么

底栏最多四项：相册、全部、收藏、照片。搜索固定在右侧。设置里选 2–4 项并排列。M3E 与 Fluent 默认悬浮胶囊覆盖内容，关闭悬浮底栏后改用贴边停靠底栏；两者的悬浮底栏开关独立（M3E `floatingBottomBar`、Fluent `fluentFloatingBottomBar`），外观备份分别导出；M2 始终停靠。停靠时底栏占独立底部条带，非卡片页面的内容区、缩略图、右侧拖动条与相册/收藏/搜索等列表都在底栏上方结束，文件夹卡片仍全屏覆盖底栏。

- 相册首页记住布局、列数、排序。置顶和自定义顺序在用户表里，刷新不会冲掉。封面是该文件夹 `modifiedAt` 最新的媒体，没有自选封面。相册长按菜单可隐藏；隐藏项临时显示期间，自身路径在 `hiddenPaths` 里的相册改为显示“取消隐藏”（多选只提交直接隐藏的路径，祖先路径隐藏的子目录仍只显示隐藏）。取消隐藏只改用户表并刷新小部件，不重扫。设置 → 安全的「隐藏的文件夹」按当前快照列出自身路径命中 `hiddenPaths` 的文件夹，每项可直接取消隐藏；隐藏的照片/视频和已不存在的路径不列出，隐藏项锁开启时列表随 5 分钟解锁窗口锁定，锁关闭时直接可管理。
- 内容网格按文件夹记住排序、分组、布局、列数、文件名和过滤。键是文件夹路径，或 `__all__`、`__favorites__`、`photo:{id}`。没存过分组的页面默认不分组；已经选过按日、按月或按年的保持原选择。内容网格的筛选、分组、视图以及相册/收藏相册的视图入口集中在顶栏最右的三点弹窗里（M3E 用 Material 3 `AlertDialog`，M2 用统一 MD2 弹窗）；排序、搜索和设置仍留在顶栏。弹窗内按筛选→分组→视图分组，分组仅在按时间排序时出现。
- 页内搜索按当前这一屏的显示名过滤，不建搜索库。底栏搜索打开独立页面，搜索当前可见索引里的相册名、路径和文件名：支持全部/相册/文件范围、多词 AND 匹配与命中高亮、类型/相册/时间/仅收藏筛选、相关度/名称/时间/大小排序，以及最多 8 条最近搜索；不新增搜索索引或磁盘扫描，收藏与隐藏内容沿用现有锁定和过滤规则。搜索结果里的文件沿用内容网格的查看器开启/关闭飞行动画：打开时从缩略图起飞，关闭时回到对应缩略图；如果当前图片已滚出屏幕或在“全部”预览之外，先在遮罩后定位到“文件”结果里的单元格再落回。
- 从网格打开查看器时带上当时的 id 顺序。查看器翻页不调用 `refresh()`。视频缩略图（网格、封面、搜索、查看器占位）不走 MediaStore 视频缩略图，改为解码视频首帧（全屏播放器首次播放前显示的那一帧），缩放目标仍为 256px 见方（保持原缩略图尺寸）；全屏播放器播放/暂停按钮视觉圆仍为 48dp、图标 24dp，可点击区域由 `AppFilledIconButton` 扩为 56dp 动作行高度（M3E/M2/Fluent 一致）。
- 视频首帧缩略图有磁盘 L2 缓存：存 `filesDir/thumbs/video`，单一规格 256px 最大边、WebP 质量 75（失败退回 JPEG 80），单条上限 256KB 超过则放弃写入；键为 `版本|路径|文件 mtime|文件大小`，读取命中时刷新 mtime 作为近似 LRU，写入用临时文件原子替换，超过总量时删除最旧条目且保护刚写入的一条。总量上限存在 `app_settings.json.videoThumbnailCacheLimitMb`，默认 300MB，范围 50MB–3GB（越界归一/备份校验拒绝），设置 → 数据 → 缓存里提供 50MB/100MB/200MB/300MB/500MB/1GB/2GB/3GB 预设入口；非预设值也会出现在列表里。该上限随外观备份（`settings-appearance.json`，也被“设置”分类和“导出全部”zip 包含）导出；恢复外观时校验范围后写回，旧备份缺该字段则保留当前值，恢复成更低上限会立即裁剪磁盘缓存。设置页修改上限同样立即按新上限裁剪。清除缩略图缓存会同时删除内存、图片/查看器解码缓存与整个 `thumbs`（含 `video`）。图片封面仍走原有 MediaStore/文件解码路径。
- 查看器打开飞行前先预热当前页封面（内存命中同步生效，磁盘命中数毫秒，冷首帧解码最多额外等 150ms，与页面尺寸读取并行），网格/搜索/收藏与查看器内的 `CoverThumbnail` 统一传 `modifiedAt` 以共用 `mtime|path` 内存键，避免视频因首帧解码慢而在飞行期间无图可画。
- 视频页支持双指捏合缩放（1–10x，受查看器 `allowZoom` 控制）与放大后的单指平移；手势与点击切控件、长按 2x、竖向音量、横向翻页合并为一套指针状态机，避免同时触发。放大时由查看器锁定翻页，松手按图片查看器同一套阈值回弹/夹紧；切页或离开视频页时重置缩放。缩放只作用在视频画面层，顶/底栏与传输栏不跟随。
- 视频页点击隐藏控件时，顶部栏、底部栏与传输栏的布局占位随同一段快速动画收回，视频画面重新按整个窗口适配放大（控件显示时恢复原布局）；图片页仍保留原有占位不改变画面大小。关闭飞行开始时冻结当前展开比例，落点仍按实际视口计算。隐藏后的栏不再拦截点击或拖动。
- 进入全屏查看器时统一收起输入法：查看器打开即清焦点并隐藏 IME（覆盖网格、搜索结果、收藏、相册与外部 VIEW 等所有入口），搜索结果打开文件/相册与页内搜索点开媒体时也先清焦点再进入，返回后搜索框保持失焦、不会自动重弹键盘。
- 选择只属于当前页面（媒体或相册），换页清空。相册网格格子和列表行复用媒体网格的左上角勾选控件（`SelectionMark.GridCheck`）：整格点击、选中/取消反馈、拖动涂抹和出现/勾选动画保持一致，不再使用右上角勾选。复制和移动打开全屏选择器。目标目录必须已经存在，应用不会为了落文件去 `mkdirs`。同名时每次操作问一次：重命名、跳过或覆盖。覆盖直接替换，不进回收站。
- 默认删除进回收站。回收站留在快照里，普通相册和「全部」里不显示，相册列表末尾合成一项。恢复、清空、永久删除都走 `applyChange`。
- 照片配置只存名称和来源（文件夹路径，或收藏的文件），不存媒体 id 列表。打开时用当前快照过滤。来源可以标成受保护：照片配置锁开着且本进程没解锁时，这些来源不贡献媒体，配置本身还在。
- 图片编辑器做裁剪、旋转、翻转、改尺寸、画笔、马赛克、模糊、撤销。没有滤镜。工作图最长边 2048。打开时按 EXIF `Orientation` 把像素摆正，保存时该标签写成 `1`，其余非尺寸 EXIF 写回。视频不进编辑器。
- 六把锁：整个应用、隐藏项、排除项、删除、收藏、照片配置。方式是关、PIN、图案或生物识别。生物识别必须另存 PIN 或图案。解锁只活在当前进程。隐藏项解锁后显示 5 分钟。关着的锁等于没有这层过滤。排除锁不把已排除路径扫回快照，只拦住查看和修改排除列表。隐藏项锁开启且未在 5 分钟窗口内时，`Unhide` 也要先解锁（`changeBlocked` 拦截）；`Hide` 不拦。
- 外部 `VIEW` 只打开解析出的那一个文件。`PICK` / `GET_CONTENT` 用 FileProvider 返回所选路径。`EDIT` / `CROP` 打开编辑器。可以设壁纸。没有打开系统相机的入口，也没有动态「相机」快捷方式。
- 桌面小部件绑定一个文件夹，封面用自动封面。目录没了就显示空状态。
- 设置分外观、浏览、查看、安全、数据。主题立即生效。语言会重建 Activity。导入导出按类别，坏文件不覆盖该类。不读、不写旧的 `gallery.db`。
- 外观页最上方是主题风格切换：`m3e`（默认，Material 3 Expressive，现有界面不变）、`m2`（Material 2 皮肤）或 `fluent`（Fluent 皮肤）。M2 是叠在 M3E 根主题下的一层嵌套 `MaterialTheme`。M2 使用自己的一套经典主题色（`ui/settings/M2ThemePresets.kt`，取自 TiebaLite 的 23 个预设：11 个“经典配色”+ 12 个“Material Design 配色”），M2 选择保存在独立字段 `m2ThemeColorSource`（默认 `m2_material_blue`），与 M3E 的 `themeColorSource` 互不覆盖；可选 `monet`（壁纸 accent1）和 `custom`（使用 M2 独立的自定义 HEX `m2CustomAccentHex`，不与 M3E/Fluent 共用）。每个预设/自定义/壁纸色在 M2 下都通过 `ui/Material2Palette.kt` 生成独立的 Material 2 配色：亮色主色填充使用预设种子（白字可读归一化），深色遵循经典 MD2 配对（200 调亮种子填充 + 深色标签；自定义/壁纸种子抬亮到黑字 >=4.5:1），单一强调色（可读的 accentText，预设用精确深色种子，自定义/壁纸深色目标 >=7:1）与 `tertiary`/容器角色全部收口到同一色相，不保留 M3 的第三强调色；表面为 `#FAFAFA`/`#FFFFFF` 或 `#121212`，87%/60% 内容强调，固定 MD2 错误色，再把 `ColorScheme` 角色桥接回 M3 主题名供页面读取；M2 下隐藏仅属于 M3E 的“配色风格”卡片。M2 子树关闭 Compose 的 `DefaultElevationOverlay`（`ui/Material2Skin.kt` 提供恒等 overlay），顶栏/底栏/弹层/对话框直接使用调色板最终色，避免深色下被提亮成 `#282828/#353535/#393939`；顶栏始终自绘状态栏条（父级已消费 insets 时为 0 高），独立 Activity 框架在 M2 下用顶栏色填充系统栏区域；M2 底部弹层遮罩固定为 32% 黑（不用 `onSurface`，深色下它是白色），M2 对话框窗口统一由 `ui/SystemBars.kt` 设置透明系统栏与图标明暗并屏蔽平台二次压暗；全屏浏览在 M2 下使用独立 `M2Roles` 视图角色（`viewerStage`/`viewerStageDark`/`viewerChrome`）而非 M3 桥接的 `surfaceContainer`/`inverseSurface`；M2 层内 M3 `LocalContentColor` 取 87% 高强调合成色，与 M2 组件自己的 87/60/38% 强调层级一致；系统深浅色切换不在 `configChanges` 中拦截 `uiMode`，Activity 随系统重建以同步平台主题、语言包装 Context 与边到边状态。M2 配色页按两组显示 56dp 单选行（28dp 圆形色块 + 名称 + radio）。替换字体、右上角菜单、底栏、对话框、底部弹层、顶栏（含设置页大标题栏）、输入框、加载与进度指示、提示条，以及按钮、开关、复选/单选框、滑块、设置卡片/行、编辑器工具 tabs 与 chips、收藏双视图 icon tabs、设置方向单选行的外观；菜单使用 MD2 的 14sp/87% 强调层级，排序等长单选组走列表式 bottom sheet，详情/关于等弹层使用 56dp header 与 16dp 内边距；底部弹层使用 M2 的滑入/遮罩/拖拽关闭形态；M2 下修正拍摄时间使用自绘 MD2 日历与输入式时间选择器，搜索页使用 56dp 抬升搜索框，设置里的方块选项改用官方 Compose Material 2 `FilterChip` 风格的 choice chip；设置页在 M2 下使用标准 56dp MD2 顶栏（20sp Medium 87% 标题、72dp 返回键线）、1dp 卡片阴影、56/72dp 行高与 1dp 12% 分隔线，对话框统一使用 MD2 surface 而非 M3 containerColor；普通对话框复用 TiebaLite 的 MD2 规格（最大宽 310dp、4dp 圆角、24dp 上下与左右内边距、16dp 标题/正文/按钮间距、2dp 圆角文字按钮、12dp×4dp 按钮内边距、强调色按钮文字）；M2 动效使用 MD2 时长/标准缓动曲线（`ui/Material2Motion.kt`），Tooltip 气泡改为 4dp 圆角、反色底与 12sp 正文。业务屏幕、多选、浏览导航、网格、拖动条、索引和查看器转场不读风格。M2 分叉只写在 `ui/Material2Skin.kt`、`ui/Material2Palette.kt`、`ui/Material2Motion.kt`、`ui/SystemBars.kt`、`ui/settings/M2ThemePresets.kt`、`ui/AppControls.kt`、`ui/AppInputs.kt`、`ui/AppFeedback.kt`、`ui/AppSheet.kt`、`ui/AppAlertDialog.kt`、`ui/ExpressiveMenus.kt`、`ui/M2Components.kt`、`ui/GalleryChrome.kt`、`ui/SelectionTopBar.kt`、`ui/settings/SettingsComponents.kt` 等包装层里；MD2 token 集中在 `M2Tokens`，不再在调用点写死透明度/圆角。 Fluent 是第三套皮肤：`NextTheme` 保留 `MaterialExpressiveTheme` 根，再嵌套显式传参的 `FluentTheme(aliasTokens, themeMode)`；品牌色由 `ui/FluentPalette.kt` 的 `GalleryAliasTokens` 生成 16 阶 `brandColor` ramp（Color10 最深 → Color160 最浅，浅色 Color80 填充保证白字 ≥4.5:1，深色用 Color100），中性色与状态色沿用 Fluent 默认 token；M3 `ColorScheme` 由同一文件桥接 Fluent token（primary/容器/表面阶梯/轮廓/错误/固定色），供仍读 `MaterialTheme.colorScheme` 的页面自动跟随；Fluent 配色只有 8 个品牌预设（`ui/settings/FluentThemePresets.kt`，默认 `fluent_blue`）加 `custom`（使用 Fluent 独立的自定义 HEX `fluentCustomAccentHex`），独立存于 `fluentThemeColorSource` 与 `fluentCustomAccentHex`，没有系统壁纸源，切换皮肤不改写 M3E 的 `themeColorSource`/`customAccentHex`、M2 的 `m2ThemeColorSource`/`m2CustomAccentHex`；三种风格的自定义主题配置在外观备份中按风格独立导出与恢复；Fluent 下隐藏 M3E 的“配色风格”卡片，悬浮底栏开关独立存 `fluentFloatingBottomBar`；Fluent 色表页显示 Fluent 预览卡 + 8 预设网格 + 自定义 HEX 编辑；Fluent 字阶（`AppTypographyFluent`）映射到 Fluent typography token，中性与状态语义另由 `FluentRoles`（`ui/FluentSkin.kt`）提供给包装层和查看器。Fluent 界面细节：形状按 8dp 卡片/图标井（`FluentTokens.CardCorner`/`IconWellCorner`）与 4dp 控件（按钮、输入、复选）分两级，设置页改按 Windows 11 设置的结构：页面底与设置顶栏/状态栏条为 CanvasBackground（`FluentRoles.settingsPage`，新增 `textSecondary`/`textDisabled`/`dangerText` 角色，卡片边改 Stroke2、分隔线仍 Stroke2），卡片仍是自绘 `FluentCard`（Background2 + 细边、无落影，替代带阴影的 BasicCard），分组标题移到卡片外由 `AppSettingsSection` 统一（Body1Strong、16dp 左线、可选右侧当前值）；设置图标井是 36dp 圆角方块（不再用圆形），设置行标题 Body1（首页/强调行 Body1Strong）、摘要 Caption1、16/12 padding、单行最小 56dp、双行最小 68dp、分隔线按图标起始位内缩；导航/选择行尾部统一 20dp 中性 chevron，破坏性操作（清除缩略图缓存、清除解锁方式、清除凭据）用 DangerForeground1 文字并配 `ArrowForward` 尾部图标；外观页的皮肤/配色/深色模式与查看页屏幕方向改为 `FluentRadioRow` 单选列表（56dp 行、尾部 radio、Background1Selected 高亮），底栏预览单独成节、四个槽位为 56dp 复选行（尾部上移/下移图标 + 右侧 40dp 复选槽）；配色页去掉旧的 166dp 预览卡和 3 列预设网格，品牌预设区是 8 个 56dp 单选行（28dp 品牌色圆点 + 尾部 radio），自定义颜色区为单选行 + 选中后展示带色点的 HEX 编辑行；数据页备份区只保留一枚品牌 Filled 主按钮（导出全部），单独导出/导入为等宽描边按钮、整包导入为全宽描边按钮，清除缓存与导出诊断改为带 chevron 的操作行，分类对话框为 52dp chevron 行列表；对话框列表用 `FluentDialogListRow`（52dp、24dp 键线、尾部 radio 或 chevron），恢复预览清单行高 68dp/12dp 内边距；安全页各分组（解锁方式、需要解锁的操作、隐藏的文件夹、排除的目录）标题移出卡片，换/清解锁方式为操作行，权限入口为单独卡片，解锁方式选择流程改为卡片单选行 + 底部并排取消/继续按钮；复选框/单选框改为 40dp 槽位 + 20dp Fluent token 视觉（交互式带按压态，行内由整行负责切换），导航槽配置与恢复备份列表都改为整行可点、右侧 40dp 复选槽；底栏跟随 Fluent 自己的 `fluentFloatingBottomBar` 开关（与 M3E 的 `floatingBottomBar` 独立），开启时用 Fluent token 自绘悬浮胶囊（品牌填充选中圆、1dp Stroke1 边、`fluentSoftShadow` 14% 柔和阴影、48dp 目标），关闭时用 Fluent `TabBar`（所有槽位和搜索始终显示本地化标签）；`FavoritesHome` 的文件/文件夹切换用 Fluent 文字标签页（标题槽够宽且字体 <1.3x 时带图标，选中项品牌墨水 + 2dp 品牌下划线，不再用方块分段按钮）；相册、网格、照片集、多选、搜索、文件夹选择器与编辑器顶栏使用 Fluent `AppBar`（纯文本标题；`ui/FluentComponents.kt` 的 `rememberFluentAppBarTokens` 把背景统一为 Background1，设置页可传入 CanvasBackground 使大标题与内容同底，字体 ≥1.3x 改用 Body1Strong/Caption2，字体 ≥1.5x 时多选摘要副标题让位以免 56dp 标题带裁切，`textPadding` 起始缩进用 `FluentTokens.TopBarTextStart`（16dp，原 token 8–12dp）让最左侧标题略微内移；无纯文本标题的页面保留 Fluent token 自绘条，其标题起始同样保持 16dp），设置页返回箭头显式 `flipOnRtl = true`；按钮、图标动作、开关、复选、单选、分段按钮/按钮组、输入框、对话框、菜单、进度、提示条和搜索框由 `ui/FluentComponents.kt`、`ui/AppControls.kt`、`ui/AppInputs.kt`、`ui/AppAlertDialog.kt`、`ui/AppFeedback.kt`、`ui/ExpressiveMenus.kt` 等包装层按 Fluent token 绘制；choice chip 用自绘 `FluentChoiceChip`（Fluent 自带 BasicChip 会 `clearAndSetSemantics` 写死英文状态并丢掉点击语义）；底部弹层保留 M3 `ModalBottomSheet` 宿主（Background2、8dp 顶圆角、40% 黑遮罩、Fluent 顶把手），`AppSheetTitle`/`M2SheetDivider` 有 Fluent 分支；查看器/编辑器 chrome、`VideoPlaybackBar`、`FlatSlider`、`MediaBackdrop` 走 `FluentRoles` 与桥接 scheme（深色 matte 配浅色主题时临时取深色 Fluent 调色板角色）；下拉刷新保留 M3 宿主，指示器用 Fluent 卡片底与品牌色；搜索页用 Fluent token 搜索栏。照片配置列表改为 8dp 卡片（标题/摘要/状态 + 右对齐编辑/删除），配置编辑器用顶部 Fluent AppBar + 卡片表单（名称、收藏来源、相册来源）与底部右对齐取消/保存条，选中的来源行内展开整行可点的保护开关，不再把两列复选框平铺成表格；日期胶囊在 Fluent 下用 Background2 + Stroke1 细边与柔和阴影。Fluent v2 的已知缺口：没有 Slider、下拉刷新、日期/时间选择器、模态 BottomSheet 和独立 IconButton，这些位置保留 M3 宿主或自绘包装；已使用的 Fluent 库组件中会读英文内置文案的均已覆盖或替换（TabBar 每项传 `accessibilityDescription`、输入框传 label/hint/errorString、Snackbar/Dialog/菜单/搜索栏/Chip 自绘），未使用 Fluent 的日期/时间选择器与 Pill 组件。含 `fluent` 风格或 `fluentThemeColorSource` 的新备份在更旧版本上会被判为损坏，旧备份导入时缺该字段则回落默认值。

## 存在哪里

| 数据 | 位置 |
| --- | --- |
| 上一份完整索引 | `filesDir/index/last_snapshot.json` |
| 相册首页偏好 | DataStore `album_home` |
| 内容网格偏好 | DataStore `content_view` |
| 查看器手势与播放 | DataStore `viewer` |
| 置顶、顺序、隐藏、排除 | `filesDir/userdata/folders.json` |
| 收藏 | `filesDir/userdata/favorites.json` |
| 照片配置 | `filesDir/userdata/photo_configs.json` |
| 六把锁 | `filesDir/userdata/locks.json` |
| 语言、日期、主题（含风格 `themeStyle`、Fluent 配色 `fluentThemeColorSource`）、媒体浏览背景 | `filesDir/userdata/app_settings.json` |
| 小部件绑定 | SharedPreferences `folder_widgets` |
| 缩略图（含 `thumbs/video` 视频首帧磁盘缓存） | `filesDir/thumbs` |
| 回收站 | `{主存储}/Android/media/org.fossify.gallery.next/recycle` |

回收站路径写死这一串，不跟 debug 的 `.debug` 后缀走。

这些键不要改名：`__all__`、`__favorites__`、`photo:{id}`、`__search__`、`__external__`。FileProvider authority 是 `${applicationId}.fileprovider`。

用户能导入导出的文件是：`favorite-media.txt`、`favorite-folders.json`、`settings-appearance.json`、`settings-browse.json`、`settings-content-sort.json`、`settings-viewer.json`、`settings-diagnostics.json`。zip 只是这些文件的容器。各 JSON 的 `format` 字符串已经写进用户文件，改了旧备份就读不进来。照片配置、隐藏、排除和六把锁不在这些文件里。

## 构建

JDK 17。Android SDK 需要 `platforms;android-37.1`。`compileSdk` 是 37.1，`targetSdk` 36，`minSdk` 26。Gradle 9.5.1，AGP 9.3.1，Kotlin 2.3.10，Compose BOM `2026.11.01`，Material 3 `1.5.0`，Material 2 `1.13.0`（仅 M2 皮肤包装层）。

```bash
./gradlew :next:testDebugUnitTest --stacktrace
./gradlew :next:assembleRelease -PABI_SPLITS=true -PABI_TARGET=arm64-v8a --stacktrace
```

签名用根目录 `keystore.properties`，或环境变量 `SIGNING_STORE_FILE`、`SIGNING_KEY_ALIAS`、`SIGNING_KEY_PASSWORD`、`SIGNING_STORE_PASSWORD`。CI 在 `.github/workflows/rewrite.yml`，推送或提交 PR 到 `rewrite/material3` 或 `main` 时跑上面两条。

## 文档一览

| 文件 | 写什么 |
| --- | --- |
| `AGENT.md` | 仓库规则、构建与文案约定 |
| `README.md` | 用户说明（英语） |
| `docs/project.md` | 本文件：代码布局、运行时、行为、存储、构建 |
| `docs/removed-code.md` | 已下线功能仍留在代码里的位置 |
| `docs/file-inventory.md` | 工程文件清单（源码、资源、测试、i18n） |
| `docs/ui-inventory.md` | UI 屏幕/弹层/工具栏/组件清单 |
| `docs/skin-inventory.md` | 皮肤清单（M3E/M2/Fluent 的配色、字体、token、结构） |
| `docs/widget-wrapper-matrix.md` | 包装组件与三套皮肤映射 |
| `docs/adding-a-skin.md` | 新增 UI 皮肤指导 |
