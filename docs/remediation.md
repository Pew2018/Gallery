# Gallery 修补任务书（阶段 3–7 缺口）

日期：2026-12-05。分支：`rewrite/material3`。对照：仓库外任务书阶段 3–13 审计、`docs/contracts.md`、`docs/decisions.md`。

阶段 8–13 按契约与通过线已齐；本文件**只修 3–7 的未完成/部分完成项**。已由决策记录接受的偏离（D011 解码降级、D013 仅 phase2、D014 编辑器平台位图与 Orientation=1、阶段 13 不合并 main）**不在本修补范围内**。

交给其他 agent 时：每次只附带「执行规则」+ 下面**一个**修补阶段 + 上一修补阶段已绿的 Actions 链接。不要一次塞多个修补阶段。

## 执行规则

1. 遵守 `AGENT.md` 与 `docs/contracts.md`。契约做不到就停下来报告，不要静默改测试或另开数据路径。
2. 一次只做一个修补阶段（下表一行）。做完就停。提交说明写清「为什么这一修补算完成」。
3. 每个修补阶段结束时 CI 必须绿：`:next:testDebugUnitTest` 与 arm64 `:next:assembleRelease`（以当前 `rewrite.yml` 为准）。
4. 只改 `next/` 与必要时追加的 `docs/contracts.md` / `docs/roadmap.md` / `docs/decisions.md` 条目。不改已有 catalog 版本号；不新建第二套 workflow；不合并 `main`。
5. 界面文案用中文。优先接线已有模型与 `MediaChange`，不要重写扫描或再建索引。
6. 修补完成后把本文件对应行的状态改成「完成」，并在 `docs/roadmap.md` 的备注或本文件一览表里反映；不要把路线图里已经标完成的 8–13 改回未开始。

## 范围裁剪（明确不做）

| 项 | 原因 |
| --- | --- |
| 阶段 3「自动封面必须是最新图片」 | `docs/contracts.md` 已冻结为「该文件夹 `modifiedAt` 最新的**媒体**」，实现与契约一致；任务书原文让位于契约 |
| JPEG XL 强绑 jxl-coder / Ultra HDR gainmap / 宽色域专用通路 | D011 已接受降级 |
| 加载优先级另外两档 | D013 |
| 编辑器改用 cropper/photofilters、原分辨率导出 | D014 |
| 合并 `main`、恢复 `app/` | D007 / D014，须用户当次明确要求 |
| 阶段 8–13 行为重做 | 审计结论为完成 |

## 修补一览

| 修补阶段 | 对应原阶段 | 交付 | 通过线 | 状态 |
| --- | --- | --- | --- | --- |
| R1 | 4 | 分组倒序与显示数量接到 UI | 换文件夹后两项偏好不串；有单测或 UI 读写往返 | 未开始 |
| R2 | 4 | 工具栏最多 5 个可配置快捷动作 | 只从已实现动作里选；超限无法保存；换文件夹不串 | 未开始 |
| R3 | 5 | 查看器设置页接线 + 手势开关生效 | 设置里关掉缩放/双击/旋转/下滑后手势失效；1:1 真正进像素比 | 未开始 |
| R4 | 5 | 幻灯片控件与页面动画 | 间隔/含视频 GIF/随机/倒放/循环/动画可改且播放遵守 | 未开始 |
| R5 | 5 | 视频控件与音量/倍速 | 可拖进度、选倍速、音量手势、长按 2x 松手恢复 | 未开始 |
| R6 | 5 | 方向「按宽高比」与刘海 | AspectRatio 与 FollowSystem 行为可区分；cutout 偏好生效 | 未开始 |
| R7 | 6 | 回收站「恢复全部」+ 相册删除确认 + 删空文件夹入口 | 三项均可从 UI 走到 `applyChange`；删除类仍走删除锁 | 未开始 |
| R8 | 6 | 文件夹复制/移动/属性接到 UI | 只经 `CopyFolder`/`MoveFolder`；属性只读展示；复制移动后快照与磁盘一致 | 未开始 |
| R9 | 6 | 桌面快捷方式真正创建 | 点「快捷方式」能向启动器请求固定快捷方式（失败则中文提示） | 未开始 |
| R10 | 7+9 | 受保护照片来源与照片配置锁闭环 | 锁关或已解锁时 protected 来源有媒体；锁开且未解锁时为空且标受保护 | 未开始 |

推荐顺序就是表序：先补网格偏好与工具栏，再补查看器三块，再补文件操作 UI，最后闭环 protected。R3–R6 都动查看器，**禁止合并进同一次提交**。

---

## R1：内容网格 — 分组倒序与显示数量

### 前置

当前分支可编译；`ContentViewPreferences.setReverseGroups` / `setShowCount` 已存在但无 UI。

### 任务

1. 在内容网格的分组菜单（或紧邻的设置项）提供：
   - 「分组倒序」开关 → `setReverseGroups(folderKey, …)`
   - 「显示分组数量」开关 → `setShowCount(folderKey, …)`
2. 两个开关按当前 `destination.contentKey` 读写，与排序/分组一样 per-folder。
3. `groupMediaItems` / `browseContent` 已支持这两项则只接线，不改纯函数语义。
4. 补单测或扩展现有 `ContentBrowseTest`：同一键写入后读回；`__all__` 与某文件夹键互不覆盖。

### 通过

换文件夹后倒序与显示数量不串。Actions 绿。

### 禁止

不改过滤种类集合；不加收藏/照片相关逻辑。

---

## R2：内容网格 — 最多 5 个快捷动作

### 前置

R1 已绿。

### 任务

1. 定义「已实现动作」白名单（只含当前网格/多选真正能执行的，例如分享、删除、复制、移动、重命名、设为、打开方式、打印、旋转、改尺寸、修正拍摄时间、收藏等）。未实现的（如空文件夹删除若尚未接到 UI）不要进白名单，或等 R7/R8 后再加入。
2. 每个内容键可配置最多 **5** 个快捷动作，存在 `content_view` DataStore（键名写入 `docs/contracts.md`「内容网格」节，一经写入不得再改名）。
3. 工具栏展示这最多 5 个；多选态可继续用现有底栏/菜单，但快捷区不得出现白名单外动作。
4. 超过 5 个无法保存；提供重置为默认。
5. 单测：编码/解码往返；截断到 5；未知动作 id 丢弃且不崩。

### 通过

换文件夹快捷配置不串；保存 6 个失败或被拒。Actions 绿。

### 禁止

不引入可插件化的动作框架；不把编辑器/备份等非网格动作塞进白名单。

---

## R3：查看器 — 设置接线与图片手势

### 前置

R2 已绿（若并行分工，至少保证不与 R2 改同一偏好文件冲突）。

### 任务

1. 在设置页（或查看器溢出菜单进入的子页）暴露并写回 `ViewerPreferences`：
   - 允许缩放、双击缩放、1:1、旋转、下滑关闭
   - 最高亮度、保持亮屏（若本阶段一并露出亦可；刘海留 R6）
2. `ViewerScreen` / `ImagePage`：
   - 读 `allowZoom` / `allowDoubleTap` / `allowRotate` / `allowSwipeDownClose`，关闭则对应手势无操作
   - **实现 1:1**：按图片像素与屏幕密度把缩放设到「一个像素对一个像素」；`allowOneToOne == false` 时隐藏或禁用该按钮
3. 去掉 `ViewerScreen` 里 1:1 按钮的空 `onClick` 占位。
4. 单测：偏好读写往返；可选 UI 层纯函数测「关闭某手势后变换矩阵不变」若易抽。

### 通过

设置关掉下滑关闭后，查看器下滑不再退出。1:1 后缩放不为默认 2x 切换。Actions 绿。

### 禁止

本阶段不改幻灯片播放动画、不改视频控制器、不改解码路由。

---

## R4：查看器 — 幻灯片

### 前置

R3 已绿。

### 任务

1. 提供幻灯片设置 UI（可在 R3 的查看器设置子页继续加）：
   - 间隔、是否含视频、是否含 GIF、随机、倒放、循环
   - 动画：`None` / `Slide` / `Fade`（已有 `SlideshowAnimation`）
2. 播放路径必须读取 `slideshow.animation`：
   - `None`：直接切页，无过渡
   - `Slide`：沿用或明确横向滑页动画
   - `Fade`：淡入淡出后再停在目标页
3. `nextSlideshowIndex` / `buildSlideshowOrder` 已有逻辑则复用；补 UI 后补/扩 `ViewerSessionTest`：动画枚举不影响下一索引计算；`includeVideo`/`includeGif`/`loop` 仍成立。

### 通过

把动画设为 `None` 时切换无过渡；关掉循环时播到末张停止。Actions 绿。

### 禁止

不在这一阶段做视频手势；不调用 `repository.refresh()`。

---

## R5：查看器 — 视频控件

### 前置

R4 已绿。

### 任务

1. 应用内 `ExoPlayer` 路径（`useSystemVideoPlayer == false`）提供：
   - 可拖动的进度（seek）
   - 播放速度选择（至少 0.5 / 1 / 1.5 / 2）
   - 音量手势（竖向滑动改系统或播放器音量，选一种并在注释/文案说明）
   - 长按约 2 倍速，**松手恢复**进入长按前的速度
2. 静音、自动播放、循环、记住进度继续尊重现有 `ViewerPrefs`；若尚未在设置页露出，本阶段一并接上「使用系统播放器 / 自动播放 / 循环 / 静音」。
3. 系统播放器路径不重复做应用内手势。
4. 能单测的抽纯函数（例如速度状态机：长按前速度、长按中、松手），不要只靠 Instrumentation。

### 通过

长按加速松手后回到原速度；seek 改变 `currentPosition`。Actions 绿。

### 禁止

不引入新的视频编辑；不改回收站或扫描。

---

## R6：查看器 — 方向与刘海

### 前置

R5 已绿。

### 任务

1. `ViewerOrientationMode.AspectRatio`：根据**当前页**媒体宽高比请求横向或竖向（与 `FollowSystem` / `FollowDevice` 的 flag **必须可区分**；禁止再共用 `SCREEN_ORIENTATION_UNSPECIFIED` 且声称是按宽高比）。
2. `showInCutout == true` 时对窗口应用 `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`（或等价 API）；为 `false` 时恢复默认，避免泄漏到离开查看器之后。
3. 设置页露出「屏幕方向」六项与「显示在刘海区域」。
4. 单测：宽>高 → 横屏 flag；高≥宽 → 竖屏 flag；cutout 开关的窗口参数在进入/离开时成对设置与清理（可用小包装函数测）。

### 通过

同一张竖图在 AspectRatio 下强制竖屏方向；关闭 cutout 后离开查看器窗口属性不残留。Actions 绿。

### 禁止

不扩大 D011 的解码范围；不为 RAW/JXL 新加 SDK。

---

## R7：文件操作 — 恢复全部、删除确认、空文件夹

### 前置

R6 已绿（文件操作与查看器无强依赖；若需加速，可在 R2 之后与 R3 串行队列中按表序仍先做完 R3–R6，或由用户显式允许改序）。

### 任务

1. **恢复全部**：回收站网格提供「恢复全部」；收集当前回收站内全部 id，调用已有 `MediaChange.RestoreFromRecycle(paths)`。删除锁不挡恢复（与现契约一致）。
2. **相册删除确认**：`FolderListHome` 删除相册前弹出 Material 3 确认框，确认后再 `DeleteFoldersToRecycle`；取消不调用 `applyChange`。
3. **删除空文件夹**：在相册长按菜单或文件夹属性相关入口调用 `MediaChange.DeleteEmptyFolders`；若目标非空则中文失败信息，不静默删有内容的夹。
4. 删除类继续走阶段 9 的 `Delete` 锁门闩（已有则只接线）。
5. 单测：恢复全部路径列表顺序稳定或集合相等；空文件夹删除只影响空目录（扩展现有 `PatchSnapshotTest` / repository 测）。

### 通过

UI 三入口均可到达 `applyChange`；取消确认不改快照。Actions 绿。

### 禁止

本阶段不接文件夹复制/移动（留给 R8）；不改回收站根路径。

---

## R8：文件操作 — 文件夹复制 / 移动 / 属性

### 前置

R7 已绿。

### 任务

1. 相册长按或文件夹内菜单接线：
   - `MediaChange.CopyFolder`
   - `MediaChange.MoveFolder`
   目标目录用系统目录选择或应用内文件夹选择（选一种，文案中文说明）；成功后依赖现有 `pathRemap` 更新用户表/收藏/照片配置。
2. **文件夹属性**：只读 Material 3 页或对话框，展示路径、数量、修改时间、是否隐藏/排除等已有字段；不发明新存储。
3. 单测：copy/move 后快照条目路径与磁盘一致（可继续用临时目录 fixture）；属性展示用纯数据组装函数更好测。

### 通过

复制或移动一个夹后，原/新位置与 `IndexSnapshot` 一致；属性页不写盘。Actions 绿。

### 禁止

不改 `RECYCLE_RELATIVE_PATH`；不引入 SAF 整树作为第二索引。

---

## R9：快捷方式真正创建

### 前置

R8 已绿。

### 任务

1. 替换 `createShortcutHint` 的纯 Toast：对文件或文件夹使用 `ShortcutManager` / `ShortcutManagerCompat.requestPinShortcut`（或等价 API）请求固定到启动器。
2. 快捷方式点击后打开应用并进入对应查看器或文件夹（intent 与现有 `NextActivity` 入口一致，可复用已有 extra）。
3. 启动器不支持或拒绝时，Toast/Snackbar 中文说明，不崩。
4. 能测的部分：构建 `ShortcutInfo` 的 id/label/intent 组件名；不要求 Instrumentation 点启动器。

### 通过

在支持固定快捷方式的设备上长按「快捷方式」会弹出系统固定确认；不支持时有明确提示。Actions 绿。

### 禁止

不做 19 个彩色启动图标别名；不新增第二入口 Activity，除非现有 intent 无法表达。

---

## R10：受保护照片来源 ↔ 照片配置锁

### 前置

R9 已绿。

### 背景

`PhotoSource.protected == true` 时 `resolvePhotoConfig` 固定返回 `SourceStatus.Protected` 且媒体为空。阶段 7 原文要求「受保护来源先不显示，阶段 9 再解锁」，但阶段 9 的 `PhotoConfigs` 锁只挡住整个照片目的地，**解锁后 protected 来源仍为空**。

### 任务

1. **修订契约（允许的小改，需同步 `docs/contracts.md`）**：
   - 当 `LockKind.PhotoConfigs` 为 `Off`，或本进程已解锁该锁时：`protected` 来源按普通来源解析媒体（仍去重）。
   - 当该锁已配置且未解锁：`protected` 来源保持 `Protected`、媒体列表不含这些来源的条目；配置本身不删。
2. `resolvePhotoConfig`（或调用方）增加明确参数，例如 `photoConfigsUnlocked: Boolean`，**不要**在解析函数里直接读 Android 锁存储。
3. 照片配置编辑页提供「标记/取消受保护」开关（写回 `PhotoSource.protected`），保存前只改草稿。
4. 单测：
   - 锁关：protected 来源媒体出现且与未标记时一致
   - 锁开未解锁：status=Protected、items 为空（或仅含未保护来源）
   - 解锁后：媒体再次出现
   - 丢失的来源仍不删配置（回归）

### 通过

六处锁都关闭时，浏览结果与现在阶段 7 基线一致；仅打开照片配置锁时，受保护来源被藏。Actions 绿。

### 禁止

不新做对话框皮肤；不做旧 `gallery.db` / 旧收藏锁迁移；不把 protected 实现成改文件名或移出索引。

---

## 完成时报告格式（每个修补阶段）

与 `AGENT.md` 一致，另加：

- 修补阶段编号（R1–R10）
- 改动的主要文件
- 是否更新了 `docs/contracts.md`（仅 R2 键名、R10 保护来源语义预期会动）
- Actions 链接
- 本文件一览表对应行已改为「完成」

## 建议的提交信息骨架

```text
修补 R#: <一句话为什么算完成>

```

示例：`修补 R3: 查看器设置接通手势开关，1:1 按像素比缩放而不再空点击。`
