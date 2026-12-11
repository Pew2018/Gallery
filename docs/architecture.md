# 架构

## 模块

现在只有一个模块 `:next`，`settings.gradle.kts` 也只 include 它。不拆多模块，直到拆的理由是编译时间或依赖边界，而不是「看起来整齐」。

```
next/
  build.gradle.kts
  src/main/AndroidManifest.xml
  src/main/java/org/fossify/gallery/next/   包根，按职责分包
  src/main/res/                             主题、图标、文案
  src/test/java/org/fossify/gallery/next/   JVM 单测
```

包结构随阶段增长，预期形状：

| 包 | 职责 | 引入 |
| --- | --- | --- |
| `access` | 权限映射、`AccessSnapshot` | 阶段 1 |
| `index` | `MediaItem`/`Folder`/`IndexSnapshot`、路径规范化、`.nomedia` 判断 | 阶段 2.1 |
| `media` | MediaStore 查询、mime → kind、人像判定 | 阶段 2.2 |
| `files` | 文件系统直读、变更入口、回收站 | 阶段 2.3 / 6 |
| `userdata` | 用户表（置顶、顺序、隐藏、排除、收藏、照片配置）、DataStore | 阶段 3 / 7 |
| `browse` | 相册/内容展示纯函数（排序、过滤、分组、搜索） | 阶段 3 / 4 / 8 |
| `viewer` | 查看器会话、解码路由、详情读取 | 阶段 5 |
| `security` | 六把锁、进程内解锁、显示前过滤 | 阶段 9 |
| `system` | 外部意图分类、路径解析、文件夹小部件 | 阶段 10 |
| `backup` | 按类别导入导出（txt/json/zip）、诊断 zip、加载优先级 | 阶段 11 / D035 |
| `editor` | 图片编辑的 EXIF 回写、位图变换、滤镜与画笔 | 阶段 12 |
| `ui` | Compose 界面、主题。编辑页在 `ui/editor`，选择顶栏与动作面板在 `SelectionTopBar.kt`，选择器在 `FolderPickerActivity` / `PickerState.kt`，拖选手势在 `SelectionDragModifier.kt` | 阶段 0 起 |

## 分层

```
ui (Compose)
   ↓ 只订阅快照、只调用 refresh / 变更入口
MediaRepository
   ↓
sources: MediaStore · 文件系统      userdata: 用户表 · DataStore
        ↑
     access: 权限 → AccessSnapshot
```

- UI 不直接查 MediaStore，不遍历磁盘，不解析权限字符串。
- 扫描只在后台进行，UI 永远拿一个不可变快照渲染。
- 读取顺序是固定的：先拿 `AccessSnapshot`，再合并来源得到快照，最后才应用锁与过滤（阶段 9，`security` 包）。锁不把项目从索引里删掉，也不调用扫描器，只在显示前过滤。

## 数据流

1. **权限**：系统授权结果 → `AccessSnapshot(level, canReadMediaLocation)`。
2. **来源**：
   - `None` / `Partial`：发布空但 `complete` 的快照。
   - `Media`：只查 MediaStore 的图片与视频。
   - `AllFiles`：MediaStore + 文件系统遍历，按规范化路径合并；两边都有时保留 MediaStore 的 id、mime 和拍摄时间，并标记 `underNomedia`。
3. **发布**：一次只跑一个扫描，`generation` 递增，完成时 `generation` 未过期才替换；取消或过期丢弃；上一份 `complete` 快照在新快照完成前继续显示。冷启动先 `hydrate` 磁盘上的上一份 complete，再后台全量扫描。
4. **界面**：只读当前快照。排序、分组、列数、列表/网格是用户偏好，另存，不写进扫描结果。
5. **搜索**：文件夹、收藏文件、照片配置网格和「全部」在顶栏里按显示名过滤当前这一屏。底栏搜索是独立页面，按文件夹名过滤主页那份相册列表。都不写搜索库。删除仍走 `applyChange`，页内结果用修补后的快照重算。
6. **锁**：读完快照之后、显示之前过滤。隐藏锁未解锁时隐藏项仍不显示；解锁后 5 分钟内显示层把隐藏路径当空集，快照里的条目还在。排除锁不把已排除路径扫回快照，只拦住查看和修改排除列表。应用锁挡住整个首页，删除锁拦住 `Delete*` 变更，收藏锁和照片锁挡住对应目的地。六把锁都关闭时，这些过滤是恒等的。
7. **系统入口**：`VIEW` / 相机回看把一条路径交给查看器，会话里只有这个 id。`PICK` / `GET_CONTENT` 在同一份快照上选择，结果经 FileProvider 返回。`EDIT` / `CROP` 以及查看器里的「编辑」打开图片编辑器；视频只显示「无法编辑视频」。编辑器读写的是这个文件，不另建索引。保存后 `refresh` 让快照跟上。文件夹小部件读同一份快照缓存的自动封面，不另建索引。
8. **导入导出**：设置「数据」页按类别导出收藏媒体（txt）、收藏文件夹与各项设置（json），或打进同一个 zip。导入 zip 等于逐类导入；坏文件不覆盖该类。不含照片配置、隐藏、排除、锁，也不打开旧应用的 `gallery.db`。加载优先级只走阶段 2 的 `scanIndex`。

## 存储

| 数据 | 位置 | 引入 |
| --- | --- | --- |
| 扫描结果 | 内存快照；上一份 `complete` 另存 `filesDir/index/last_snapshot.json` 供冷启动先展示再重扫（D010） | 2.x |
| 相册首页视图偏好 | DataStore `album_home`（布局、竖/横列数、排序、方向、随机种子） | 3 |
| 内容网格视图偏好 | DataStore `content_view`（按文件夹键；`__all__`、`__favorites__`、`photo:{id}`。`__search__` 仍是合成键，搜索页不再往上写网格偏好） | 4 / 7 / 8 |
| 置顶、自定义顺序 | `filesDir/userdata/folders.json`（schemaVersion=1），扫描不读 | 3 |
| 隐藏、排除 | `filesDir/userdata/folders.json` 的 `hiddenPaths` / `excludedPrefixes` | 6 |
| 收藏 | `filesDir/userdata/favorites.json`（schemaVersion=1，文件与文件夹路径） | 7 |
| 照片配置 | `filesDir/userdata/photo_configs.json`（schemaVersion=1，只存来源，展示时用当前快照过滤） | 7 |
| 六把锁 | `filesDir/userdata/locks.json`（schemaVersion=1，PIN / 图案 / 生物识别及备用方式） | 9 |
| 文件夹小部件绑定 | SharedPreferences `folder_widgets`（每个小部件一条文件夹路径，可选显示名称） | 10 |
| 语言、日期格式、加载优先级、主题 | `filesDir/userdata/app_settings.json`（schemaVersion=1）。含深浅色 / 主题色源 / 调色板 / 自定义 HEX。`loadPriority` 只有 `phase2` | 11 / D034 |
| 设置外壳 UI | `ui/SettingsScreen.kt` + `ui/settings/`（MaterialNG 分类首页与主题页） | D034 |
| 备份包 | zip：`album_home.json`、`content_view.json`、`viewer.json`、`folders.json`、`favorites.json`、`photo_configs.json`、`locks.json`、`app_settings.json`。不含 `gallery.db` | 11 |
| 缩略图缓存 | `filesDir/thumbs`。目录不存在时清除为空操作 | 11 |
| 诊断包 | zip：`versions.txt` 与 `logs/` 下的日志文件。不含 `gallery.db` | 11 |
| 查看器手势 / 播放设置 | DataStore `viewer` | 5 |
| 查看器会话顺序与视频进度 | 进程内 ViewModel（旋转保留，不进索引缓存） | 5 |
| 回收站 | `Android/media/org.fossify.gallery.next/recycle` | 6 |

**扫描实现不读用户表；用户表不参与扫描结果。** 这条是两个阶段共同的验收点，破坏它会导致刷新把用户选择冲掉。

## 线程与生命周期

- 扫描、MediaStore 查询、文件遍历都在后台调度器；UI 用协程收集状态。
- 查看器的顺序列表在进程内保存，按传入的 id 顺序滑动，不重新查询全库，代码路径里没有 `refresh()`。
- 解锁状态只活在当前进程内（阶段 9，`SecurityViewModel` / `UnlockSession`）。隐藏项临时显示 5 分钟，其余锁保持到进程结束。旋转不写盘，进程结束后全部重新上锁。

## 回收站与变更入口

固定根目录 `{primaryExternal}/Android/media/org.fossify.gallery.next/recycle`（契约字面包名，不跟 debug `.debug` 后缀），保留原相对路径。默认删除进回收站，可恢复单张、选中项和全部，可清空。回收站项留在 `IndexSnapshot` 内，展示层从普通文件夹/全部中滤掉，并在相册列表末尾合成「回收站」。

写操作统一经 `MediaRepository.applyChange` → `FileMediaChangeExecutor`（磁盘）→ `patchSnapshot`（内存）→ 写 `SnapshotCache`；`pathRemap` 同时交给 `FolderUserStore`、`FavoriteStore`、`PhotoConfigStore`。隐藏只滤展示；排除写入用户表并在下次全量扫描时传入 `excludedPrefixes`。照片配置不写入媒体列表，打开时用同一份快照按来源过滤。

## 与旧应用的关系

`main` 上的旧应用是行为参照，不是依赖：不引用它的类，不编译它，不读它的 `gallery.db`。只在任务写明「允许阅读」时去读它，并把结论写成新测试，而不是把旧文件拷进 `next/`。
