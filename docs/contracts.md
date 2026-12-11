# 契约

这里的类型名、字段名、键名和语义是后续所有阶段的共同语言。**不得改名、不得改字段含义、不得换主键。** 实现做不到就停下来报告，不要改测试、不要另开数据路径。

字段都用 Kotlin 表述；`?` 表示可空。

## AccessLevel

```kotlin
enum class AccessLevel { None, Partial, Media, AllFiles }
```

- 由系统授权结果映射而来。**只有 access 层解析权限字符串**，其他层只读 `AccessSnapshot`。
- `AllFiles` = 可以读取带 `.nomedia` 的目录，**同时视为可看普通媒体**。
- `Media` / `AllFiles` 才算「能看到媒体」；`None` / `Partial` 时发布一份 `complete` 的空快照，并保留该 `accessLevel`。

## AccessSnapshot

```kotlin
data class AccessSnapshot(
    val level: AccessLevel,
    val canReadMediaLocation: Boolean,
)
```

阶段 1 起，扫描与界面只读这个快照。

## MediaItem

```kotlin
data class MediaItem(
    val id: String,              // 规范化绝对路径，唯一主键
    val displayName: String,
    val folderPath: String,
    val mime: String,
    val kind: MediaKind,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val takenAt: Long?,          // 可空：文件系统来源常常没有
    val durationMs: Long?,
    val mediaStoreId: Long?,     // 有 MediaStore 记录时写入
    val underNomedia: Boolean,
)
```

## MediaKind

```kotlin
enum class MediaKind { Image, Video, Gif, Raw, Svg, Portrait }
```

## Folder

```kotlin
data class Folder(
    val path: String,
    val name: String,
    val count: Int,
    val coverPath: String?,
    val modifiedAt: Long,
)
```

`count`、自动封面、`modifiedAt` 由扫描写入；置顶、自定义顺序属于用户数据，**不写进扫描结果**（阶段 3）。

## IndexSnapshot

```kotlin
data class IndexSnapshot(
    val generation: Long,
    val folders: List<Folder>,
    val items: List<MediaItem>,
    val accessLevel: AccessLevel,
    val complete: Boolean,
    val scannedAt: Long,
)
```

- 不可变。同一份快照里，同一规范化路径只出现一次。
- `complete = true` 表示这份快照是完整的全量结果；`false` 只用于扫描进行中的临时态。
- 过期的扫描结果不得替换上一份 `complete` 快照。

## MediaRepository

- 暴露当前快照（可观察）、`hydrate(currentAccess)`、`refresh()`、`cancel()`。
- 同时只跑一个扫描。
- 每次 `refresh()` 递增 `generation`；完成时若 `generation` 仍是当前值才替换快照，否则丢弃。
- `hydrate` 可从磁盘恢复**上一份** `complete` 的 `IndexSnapshot`（同一套字段，不是第二索引）。仅当缓存的 `accessLevel` 不高于当前授权时采用；恢复后仍应 `refresh()`。成功扫描后覆盖写入缓存。
- MediaStore 变化后防抖 **1 秒**再 `refresh()`，防抖由监听方负责，不写进 repository 内部计时。
- 所有写操作（阶段 6 起）走同一个变更入口 `MediaRepository.applyChange(MediaChange)`，改完用纯函数 `patchSnapshot` 修补当前 complete 快照并递增 `generation`，只重建受影响文件夹聚合；**不为单次删除再跑全量扫描**。下拉刷新 / MediaStore 防抖仍走 `refresh()`。
- `MediaChange` 覆盖：删除进回收站、恢复、清空、复制/移动/重命名、旋转/改尺寸/修正拍摄时间、空文件夹删除、文件夹复制/移动/删除、隐藏/取消隐藏、排除/取消排除。
- `MediaChangeResult` 含 `ok`、`message`、`affectedFolderPaths`、可选 `pathRemap`；隐藏/排除为 `userOnly`，不改快照。

## 路径规则

- `id` 永远是**规范化绝对路径**：折叠 `.` 与 `..`、合并重复斜杠、去掉尾部斜杠（根目录除外）。
- 同一路径在一份快照里只出现一次；MediaStore 与文件系统结果按这个键合并。
- **`.nomedia`**：某文件的任一祖先目录含 `.nomedia`，则 `underNomedia = true`。这类文件只在 `AllFiles` 时纳入快照；拿到 `AllFiles` 后它们默认可见。
- 跳过 `Android/data` 与 `Android/obb`。
- 排除前缀在合并之后去掉；「手动加入文件夹」的额外列表先留空（阶段 2.3）。

## 固定的键与常量

| 名称 | 值 | 引入 |
| --- | --- | --- |
| 全部内容 | `__all__` | 阶段 4 |
| 用户文件夹表 | `filesDir/userdata/folders.json` | 阶段 3 |
| 相册首页 DataStore | `album_home` | 阶段 3 |
| 内容网格 DataStore | `content_view`（键为 URL 编码的文件夹路径或 `__all__`） | 阶段 4 |
| 查看器 DataStore | `viewer` | 阶段 5 |
| FileProvider authority | `${applicationId}.fileprovider` | 阶段 5 |
| 回收站根目录 | `Android/media/org.fossify.gallery.next/recycle` | 阶段 6（正式包名后仍固定此路径，D012/D014） |
| 正式 applicationId | `org.fossify.gallery`（debug 后缀 `.debug`） | 阶段 13 |
| versionCode | 从根 `gradle.properties` 读取，须 > 30 | 阶段 13 |
| 收藏内容键 | `__favorites__` | 阶段 7 |
| 照片配置内容键 | `photo:{id}` | 阶段 7 |
| 收藏表 | `filesDir/userdata/favorites.json` | 阶段 7 |
| 照片配置表 | `filesDir/userdata/photo_configs.json` | 阶段 7 |
| 搜索内容键 | `__search__` | 阶段 8 |
| 扫描防抖 | `1000` ms | 阶段 2.4 |
| 隐藏项临时显示 | `300000` ms（5 分钟）。`isUnlockValid` 在 `unlockedAt + duration` 这一刻失效 | 阶段 9 |
| 锁配置 | `filesDir/userdata/locks.json`（schemaVersion=1） | 阶段 9 |
| 外部查看键 | `__external__` | 阶段 10 |
| 文件夹小部件 | SharedPreferences `folder_widgets`（`widget.{id}.folder`、`widget.{id}.show_name`） | 阶段 10 |
| 应用设置 | `filesDir/userdata/app_settings.json`（schemaVersion=1） | 阶段 11 |
| 语言 | `language`：`auto`、`en`、`zh-rCN`、`zh-rTW`、`vi`、`ru`、`fa`、`ar`、`az`、`bn`、`bqi-rIR`。读旧值时 `system`→`auto`，`zh`→`zh-rCN` | 阶段 11 / D034 |
| 日期格式 | `dateFormat`：`system`、`ymd`、`dmy`、`mdy` | 阶段 11 |
| 深浅色 | `uiModeNight`：`0` 跟随系统、`1` 浅色、`2` 深色 | D034 |
| 主题色源 | `themeColorSource`：`monet`、`custom` 或预设 id（见 ThemeColorUtils 目录） | D034 |
| 调色板风格 | `themePaletteStyle`：`tonal_spot`、`vibrant`、`expressive`、`rainbow`、`fruit_salad`、`neutral` | D034 |
| 自定义强调色 | `customAccentHex`：`#RRGGBB` | D034 |
| 诊断开关 | `diagnosticsEnabled`：布尔；关闭后不再继续记录诊断 | D035 |
| 加载优先级 | `loadPriority`：只有 `phase2` | 阶段 11 |
| 用户导入导出条目 | `favorite-media.txt`、`favorite-folders.json`、`settings-appearance.json`、`settings-browse.json`、`settings-content-sort.json`、`settings-viewer.json`、`settings-diagnostics.json`（可单独导入导出，或打进同一 zip） | D035 |
| 缩略图缓存 | `filesDir/thumbs` | 阶段 11 |

## 相册首页偏好（阶段 3）

- 用户表字段：`pinned`、`customOrder`。主键为规范化文件夹路径。旧 JSON 里的 `coverOverride` 忽略且不再写出。
- 扫描只更新 `Folder` 的 `count` / 自动 `coverPath` / `modifiedAt`；展示时在内存合并用户表，**不写回** `IndexSnapshot`。
- 排序模式：`Name`、`NameNumeric`、`Path`、`PathNumeric`、`Size`、`DateModified`、`DateTaken`、`Count`、`Random`、`Custom`。
- 除 `Random`、`Custom` 外，菜单可选正序或倒序，写入 `sort_descending`。再点当前项在两个方向之间切换。默认倒序：`Size`、`DateModified`、`DateTaken`、`Count`；默认正序：`Name`、`NameNumeric`、`Path`、`PathNumeric`。再点 `Random` 只更换随机种子。`Custom` 不保存方向，顺序靠上移下移。`DateModified` 的菜单文案是「修改时间」，没有单独的添加日期字段。
- 置顶组永远在前；`DateTaken` / `Custom` 的空值永远在组内最后（倒序也不提前）。
- 自动封面：该文件夹 `modifiedAt` 最新的媒体；不提供自选封面覆盖。

## 内容网格（阶段 4）

- 目的地：相册首页、单个文件夹、全部内容（`__all__`）。打开文件夹时只取 `item.folderPath == path` 的直接文件。
- 过滤 / 排序 / 分组是纯函数；多选 `Set<id>` 只活在内存，不写 DataStore / 用户表 / 快照。
- 每个文件夹键单独记住排序、方向、分组、布局、列数、显示文件名、过滤种类、快捷动作。方向键是已有的 `${encodeFolderKey}_sort_desc`，换文件夹不串。
- 内容网格排序没有 `Count` 和 `Custom`。除 `Random` 外可选正序或倒序；再点当前项切换方向。默认倒序：`Size`、`DateModified`、`DateTaken`；名称和路径（含数字序）默认正序。再点 `Random` 只更换该位置的随机种子。`DateModified` 仍显示「修改时间」。
- 快捷动作 DataStore 后缀为 `shortcuts`（完整键 `${encodeFolderKey}_shortcuts`），值为逗号分隔的 `ContentShortcutAction` 名，最多 **5** 个；未知名丢弃；超过 5 个不得保存。默认：`Share,Delete,Copy,Move,Favorite`。回收站键未配置时展示 `Restore,Delete`。

## 查看器（阶段 5）

- 从网格打开时传入 `folderKey`、当前 id、当时扁平 id 顺序；翻页只用该顺序，**代码路径不调用 `refresh()`**。
- 会话活在 Activity 级 `ViewerViewModel`；旋转保留，不进 `SavedState` / 索引缓存 / 用户表。
- 返回网格后文件夹数量仍来自同一份 `IndexSnapshot`。
- 解码失败只影响当前页；左右滑动不中断。

回收站保留原相对路径以便恢复；默认删除进回收站；回收站里的文件不出现在普通文件夹与「全部」。
相对路径规则：`{primary}/DCIM/a.jpg` → `{recycleRoot}/DCIM/a.jpg`；冲突时文件名追加 ` (n)`。相册列表末尾追加合成「回收站」项。
隐藏路径与排除前缀存在 `filesDir/userdata/folders.json`（同 schemaVersion=1 的 `hiddenPaths` / `excludedPrefixes`）；排除在下一次 `scanIndex` 经 `excludedPrefixes` 生效。路径变更后 `remapPaths` 更新置顶/隐藏/排除键。

## 收藏与照片配置（阶段 7）

- `favorites.json`（schemaVersion=1）存 `favorite_file` 与 `favorite_folder` 路径列表，以及可选的 `favorite_folder_added_at`（路径 → 毫秒时间戳，供导出收藏文件夹用）。主键是规范化绝对路径。
- `photo_configs.json`（schemaVersion=1）只存配置 id、名称和来源（`Folder` 的路径，或 `FavoritedFiles`）。不存媒体 id 列表。来源可标 `protected`。
- 收藏页和照片页用当前 `IndexSnapshot` 过滤：`resolveFavorites` / `resolvePhotoConfig`。来源文件夹不在快照里时配置仍保留，该来源标为不可用。同一媒体被多个来源命中时按 id 去重。
- `resolvePhotoConfig(..., photoConfigsUnlocked=)`：当 `LockKind.PhotoConfigs` 为 `Off` 或本进程已解锁时，`protected` 来源按普通来源解析媒体；锁已配置且未解锁时，这些来源为 `Protected` 且不贡献媒体，配置本身不删。
- 写操作产生 `pathRemap` 后，`FavoriteStore` 与 `PhotoConfigStore` 一并改写路径。

## 搜索（阶段 8）

两套搜索，互不代替。

- **页内文件名**：文件夹（含回收站）、收藏的文件、照片配置正在浏览的网格、「全部」。顶栏最右侧是搜索图标。点按后这一条顶栏换成返回、无描边输入框和清除；筛选、排序、视图先让开。匹配规则是 `searchMedia`：对当前这一屏的 `displayName` 做不区分大小写的包含匹配。空白查询不过滤，仍显示这一屏。没有命中时网格是空的。排序、分组、类型筛选作用在筛完的结果上。查询按内容键记在进程内（`LibrarySession`），离开再回来仍展开搜索框；进程结束清空。系统返回或顶栏返回先收起搜索并清空这次输入。多选时顶栏换成多选栏，筛选继续有效；取消多选后，还有关键字就回到搜索框。
- **文件夹名**：底栏搜索圆钮打开独立的 `SearchActivity`（`GalleryDestination.Search`）。空白查询不列出文件夹。有输入后用 `filterAlbumsByName` 过滤主页同一份、同一排序的相册列表（主页有回收站时这里也能搜到），结果是相册行。点一个文件夹会先打开它再结束搜索页，返回落到打开搜索前的那一页，而不是搜索页。
- `__search__` 仍是合成键，`encodeFolderKey` / `isSyntheticContentKey` / `directSubfolderKey` 都不把它当文件夹路径。搜索页不再用它做全库文件网格。
- 不建搜索库、不写磁盘。删除仍走 `MediaRepository.applyChange`。快照修补后页内结果用新快照重算。

## 六处锁（阶段 9）

六把锁分开存放，互不影响。`LockKind`：`App`、`Hidden`、`ExcludedVisible`、`Delete`、`Favorites`、`PhotoConfigs`。每把锁的 `LockMethod` 是 `Off`、`Pin`、`Pattern` 或 `Biometric`。`Biometric` 必须同时保存备用 `Pin` 或 `Pattern`（`biometricBackup`）；没有备用方式的配置不能写入。

`locks.json` 只存这六把锁。读不到或 schemaVersion 不是 1 时当作全部 `Off`。不认识的字段忽略，**不迁移**旧收藏锁数据，也不读 `gallery.db`。

解锁状态只在当前进程（`UnlockSession`）。`Hidden` 从解锁时刻起 `HIDDEN_REVEAL_DURATION_MS`（5 分钟）内有效，到期时刻本身不再有效。其余五把锁保持到进程结束。

判定在读取 `IndexSnapshot` 之后、显示之前：

- 六把锁都是 `Off` 时，相册、全部、收藏、照片的过滤与没有安全层相同（隐藏路径原样传入）。
- `Hidden` 已设锁且会话仍在 5 分钟内：显示层把隐藏路径当作空集，隐藏项暂时出现。快照里的条目不删除。
- `Hidden` 未解锁，或这把锁是 `Off`：隐藏项保持隐藏。
- `ExcludedVisible` 不把已排除路径扫回快照。它只拦住查看和修改排除列表；排除仍在下一次 `scanIndex` 时由 `excludedPrefixes` 生效。锁是 `Off` 或本进程已解锁时，才能改排除列表。
- `App` 在打开时挡住整个首页，直到本进程解锁。
- `Delete` 在 `applyChange` 执行 `DeleteToRecycle`、`DeleteEmptyFolders`、`DeleteFoldersToRecycle` 之前要求解锁。`EmptyRecycle` 不是这三类，不走这把锁。
- `Favorites` 挡住收藏目的地。`PhotoConfigs` 挡住照片列表、照片配置查看和编辑。

## 系统入口（阶段 10）

- 外部 `VIEW`（`image/*`、`video/*`）和相机回看（`com.android.camera.action.REVIEW`、`android.provider.action.REVIEW`、`android.provider.action.REVIEW_SECURE`）解析出一条规范化绝对路径后，查看器会话的 `folderKey` 是 `__external__`，`ids` 只有这一条。快照里的其他 id 不带入。路径已在当前快照里时，查看器用那条 `MediaItem`；不在快照里时，用这条路径合成一条只用于显示的条目，不写回索引。
- `__external__` 是合成键。`isSyntheticContentKey` 为真。它不是文件夹路径，也不进内容网格。
- `PICK` / `GET_CONTENT` 进入选择模式。点按一项后 `setResult` 的 data 是 FileProvider Uri（authority `${applicationId}.fileprovider`），并授予调用方读权限。
- `SET_WALLPAPER` / `ATTACH_DATA`：意图里已经带了文件就直接设为壁纸，否则进入只选图片的选择模式。
- `EDIT` / `CROP` 打开图片编辑器。行为见下一节。视频不修改文件。
- `APPLICATION_PREFERENCES` 打开应用设置。这一页可以按类别导入导出收藏与设置（或打成一个 zip），也可以打开安全锁和系统权限页。
- 不提供 `OPEN_CAMERA` 入口，也不发布动态「相机」快捷方式。
- 桌面小部件绑定一个文件夹。封面只用当前快照的自动封面。目录不存在时显示空状态。点击打开该文件夹。
- 启动图标只有一个自适应图标。API 33 及以上提供 monochrome 层，由系统按动态颜色着色。不提供彩色启动图标别名。

## 备份与设置（阶段 11 / D035）

- 用户可见的导入导出是契约表里的七个独立文件。统一导出是一个 zip，里面就是这些文件，不另做整包格式。旧的 `folders.json` / `favorites.json` / `photo_configs.json` / `locks.json` 整包不再作为用户导入导出格式。
- `favorite-media.txt`：纯文本，一行一个绝对路径，空行忽略。导入后这些路径成为收藏的文件，不删除路径指向的照片。
- `favorite-folders.json`：`format`=`fossify-gallery-favorite-folders`，`version`=1，`folders[{path,addedAt}]`。
- 设置类 JSON 各自带 `format` / `version`；导入时校验，坏文件不覆盖该类。照片配置、隐藏、排除、六处锁不在这些文件里。
- 导入 zip 等于按里面的文件逐类导入；只导入其中一个文件时，其他类保持不动。导入前预览有效类别的数量。
- 不读取、不写入、不打包旧应用的 `gallery.db`。条目名等于 `gallery.db`（不区分大小写，取最后一段）时，整包拒绝。
- `app_settings.json` 的 `loadPriority` 读出来永远是 `phase2`，扫描入口仍是 `scanIndex`。另外两档会改变阶段 2 的结果，因此不提供（D013）。
- 语言按 `AppLanguage` 十一码写入；旧值里的 `zh` / `system` 读入时迁到 `zh-rCN` / `auto`。日期格式只影响界面上的时间文字，不改分组键和快照字段。主题字段缺失时用默认：跟随系统深浅色、壁纸色（`monet`）、`expressive`、`#D97197`。
- 清除缩略图缓存只删除 `filesDir/thumbs` 这个目录。它不存在，或该路径不是目录时，什么都不做。
- 诊断 zip 含 `versions.txt` 和 `logs/` 下的日志。日志目录里的 `gallery.db` 不打包。

## 图片编辑器（阶段 12）

- 外部 `EDIT`、`CROP` 和查看器里的「编辑」打开同一个编辑页。`CROP` 先进入裁剪。解析不出路径时沿用「无法打开」，不打开全部内容。
- 视频不编辑。mime 以 `video/` 开头，或扩展名是 `mp4` / `mkv` / `webm` / `mov` / `3gp` 时，显示「无法编辑视频」。外部入口点关闭后结束；从查看器进来则回到查看器。
- 打开文件时 `captureExif` 记下当时能读到的非尺寸 EXIF 和 `Orientation`。工作图最长边 2048，并按 `Orientation` 把像素摆正。
- 编辑页可以滤镜、裁剪、旋转、改尺寸、水平/垂直翻转、调笔宽和颜色、马赛克、模糊、撤销。滤镜是 `ColorMatrix`。不使用 Oxygen 对话框，也不编辑视频。
- 另存：同目录使用 `原名_edited`（jpg / png / webp 保持原扩展名，其余改为 `.jpg`），或 `ACTION_CREATE_DOCUMENT`。覆盖：只允许 jpg / jpeg / png / webp，先写临时文件再替换，然后 `MediaScannerConnection.scanFile`。保存后调用 `refresh`，让当前快照跟上。
- `mergeExifForSave` 把进入时的非尺寸标签盖到编码结果上。目标文件自己的宽高保留。`Orientation` 写成 `1`，因为像素已经摆正，避免系统再转一次。看起来的方向与进入编辑器时一致。

## 文件系统来源的扩展名白名单

`jpg` `jpeg` `png` `webp` `gif` `heic` `heif` `avif` `jxl` `svg` `bmp` `dng` `nef` `cr2` `arw` `orf` `rw2` `raf` `pef` `srw` `mp4` `mkv` `webm` `mov` `3gp`

不在表里的文件即使有 `AllFiles` 也不进快照。

## 选择与选择器（D056–D058）

- **选择状态**只属于当前页面：`SelectionState(scope, ids, anchor)`，`ids` 是规范化绝对路径的 `Set`。`scope` 只有 `Media` 与 `Folder` 两种；从相册页切到媒体页（或反过来）会清空选择，不做跨容器选择集。`anchor` 是一次连续刷选的起点，松手后移到最后一个经过项。
- **选择顶栏**固定为「退出 / 计数与摘要 / 收藏 / 更多 / 删除」，不读用户配置的浏览快捷方式。复制到、移动到、分享在「更多」面板的「转移」分组里。
- **文件夹选择器**（`FolderPickerActivity`）是独立窗口，返回 `PickerResult(folders, files)`。它内部有两个互不相关的状态：`cursor`（浏览位置）与 `chosenFolders`/`chosenFiles`（勾选集合），所以「浏览 A、已勾 B 与 C」成立。
  - 目的模式只接受文件夹，且拒绝同时勾选父子层（`relatedFolders`）。
  - 源模式可同时勾选文件夹与文件。
  - 「新建文件夹」是唯一允许创建目录的入口（`createFolder`）；输入路径与复制/移动的目标都只做校验，不存在就报错。
- **目标校验**（`validateDestination`）在确认前执行，返回 `Missing / NotDirectory / NotWritable / SameParent / Descendant / InRecycle / CrossVolume / LowSpace` 之一。`DestinationProblem.CrossVolume` 只拦移动，不拦复制。
- **同名冲突**每次复制/移动都询问一次，策略是 `ConflictPolicy.Rename | Skip | Replace`，可「应用于本次全部」。
  - `Rename` 保留两边，新项命名沿用 `uniqueDestination` 的 ` (1)` 规则。
  - `Skip` 不计为失败，`MediaChangeResult.skippedCount` 记数。
  - `Replace` **直接覆盖目标文件，不进回收站，不可撤销**；界面必须在选择时用错误色说明这一点；执行器在没有策略时一律退回 `Rename`。
- **捕获进快照**：`MediaChange.Copy` / `Move` 新增可选 `conflicts` 字段，缺省为空等价于历史行为（自动重命名）。`MediaChangeResult` 新增 `skippedCount`、`renamedCount`。
- **绝不自建目标目录**：`copyItems` / `moveItems` / `copyFolder` / `moveFolder` 在目标不存在时返回 `error_dest_missing`，不再 `mkdirs`；`moveFolder` / `copyFolder` 在目标是自身后代时返回 `error_dest_descendant`。
