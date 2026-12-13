# 决策记录

编号只增不改。每条写清：为什么、决定了什么、代价是什么。与最初任务书冲突的地方，以这里为准。

---

## D001 compileSdk 37.1 与 AGP 9.3.1

**背景**：任务书要求 `material3:1.5.0` + Compose BOM `2026.11.01`，同时 `compileSdk = 36`、AGP `9.2.1`。实测三者不能共存：

- BOM `2026.11.01` pin 的 Compose 1.13 构件（`ui`、`foundation`、`animation`）与 `material3:1.5.0` 在 AAR metadata 里声明 `minCompileSdk=37` 且 `minCompileMinorSdk=1`，即 **37.1**。
- API 37.1 的最低 AGP 是 **9.3.1**，仓库当时是 9.2.1。
- 降级路线也被排除：`material3:1.4.0` 里 `MaterialExpressiveTheme`、`expressiveLightColorScheme` 都是 `internal`（已从官方 sources 确认），只有 1.5.0 起才公开；而 1.5.0 的前置版本又会把 BOM 拉回需要 37.1 的线上。

**决定**：升 AGP 到 9.3.1（`buildSrc/build.gradle.kts` 与 catalog 的 `gradlePlugins-agp` 各一处），`:next` 用 `compileSdk { version = release(37) { minorApiLevel = 1 } }`，`targetSdk` 保持从 catalog 读 36，`minSdk` 保持 26。

**代价**：
- 任务书第 6 条的「compileSdk 36 / AGP 9.2.1」不再字面成立，这是本仓库唯一改动的已有版本号。
- 本地构建需要 `platforms;android-37.1`；只有 35/36 的机器跑不了，以 CI 为准。
- 每次 AGP 升级都要重新核对 AAR metadata，不能再假设「compileSdk = targetSdk」。

**回滚**：把 AGP 退回 9.2.1 时必须同时把 Compose 降到 BOM `2026.09.00` + `material3:1.4.0`，并放弃 `MaterialExpressiveTheme`（改为普通 `MaterialTheme`），因为 1.4.0 的 Expressive API 不公开。

---

## D002 从分支删除 `app/`

**背景**：任务书要求 `app/` 留在 git 树里作对照，且阶段 0 的 `git diff` 为空。它在构建上本来就是零成本（`settings.gradle.kts` 只 include `:next`），但 1056 个文件紧挨着 9 个文件的新模块，让「这条分支是什么」看不出来。

**决定**：用户确认后，用单独的纯删除提交移除 `app/`。

**代价**：
- 阶段 0 的「`app/` 保留 + diff 为空」验收条件作废。
- 阶段 13 的「不删除 `app/`」在本分支没有执行对象；合并 `main` 时需要重新确认写法（见 D007）。
- 对照旧行为要切到 `main` 读，不能在同一条工作树里直接打开旧文件。

**回滚**：`git checkout main -- app` 即可取回，`main` 上的历史与文件完整未动。

---

## D003 删除只服务旧应用的文档、工具链与 workflow

**背景**：旧应用移走后，`docs/`、`fastlane/`、`graphics/`、`scripts/`、`Gemfile`、`detekt.yml`、`lint.xml`、`.github/ISSUE_TEMPLATE`、`dependabot.yml`、`buildSrc/src` 的 Java 辅助类，以及 12 个调用 `:app:*` 或上游可复用 workflow 的 CI 文件，全部只对旧应用有意义。

**决定**：一次性删除（提交 `chore: strip the branch down to what the rewrite actually builds`），保留 `LICENSE`、`buildSrc/build.gradle.kts`（AGP 上 classpath 需要）、`.github/workflows/rewrite.yml`。

**代价**：
- 阶段 13 的「修改仍然指向 `:app` 的旧 workflow」没有对象了，届时要么从 `main` 取回，要么直接为新包名写新的 release 流程。
- 发布、翻译、商店素材的流水线在本分支不可用，需要时从 `main` 取。
- 删除不会减小 `.git`（旧历史仍在 `main` 上），只减小工作区与阅读噪音。

**回滚**：`git checkout main -- <path>`。

---

## D004 深色配色用 `darkColorScheme()`

**背景**：任务书写「API 31 及以上用动态取色，否则用 `expressiveLightColorScheme` 与对应的 `darkColorScheme`」。material3 里并没有 `expressiveDarkColorScheme`，`MaterialExpressiveTheme` 的默认深色方案就是 `darkColorScheme()`。

**决定**：按任务书的字面实现——API 31+ 走 `dynamicLight/DarkColorScheme`，31 以下浅色用 `expressiveLightColorScheme()`、深色用 `darkColorScheme()`。`NextActivity.kt` 里的 `when` 就是这个顺序。

**代价**：31 以下的深色不如浅色「expressive」，这是库的现状，不是实现遗漏。

---

## D005 保留的构建骨架

**背景**：`buildSrc` 只剩 AGP 依赖，根 `build.gradle.kts` 仍对 `ksp`、`detekt` 做 `apply(false)`，但已没有对应配置；`settings.gradle.kts` 仍有 jitpack 与 mavenLocal 仓库；`gradle.properties` 里的 `APP_ID` / `VERSION_NAME` 是旧应用的版本。

**决定**：阶段 0 不动这些。它们不参与 `:next` 的编译，改它们会把「纯删除」的提交变成混合改动。清理单独做一次提交。

**代价**：新读者会看到若干没有作用的声明；`gradle.properties` 的版本号在阶段 13 之前与 `:next` 无关，容易误读。

**何时处理**：阶段 11 没有收这一项。仍留到单独的清理提交，或阶段 13 改包名时一起处理。

---

## D006 历史压成一条提交

**背景**：阶段 0 的 6 个提交是逐步试出来的（插件按 id、Compose 版本回退再前进、AGP 上调、删 `app/`、删旧工具链），读起来像调试日志。

**决定**：保留与 `main` 的共同祖先，把 6 个提交压成一条「重写起点」，用 `--force-with-lease` 推送到 `rewrite/material3`。不做孤儿根提交，因为那会让阶段 13 与 `main` 合并变成 unrelated histories，并且会顺手删掉 `main` 上的 `app/`。

**代价**：分支上不再有每一步的过程记录；过程说明改由本文承接。

**回滚**：压缩前的 tip 是 `8cd09fab9`（其父链含 `27cc2a3d3`、`b343c8f93`、`ece5e6135`、`0cc5b611f`、`60f622daf`）。只要这些对象还在 `origin` 的 reflog 或本地仓库里，`git reset --hard 8cd09fab9` 即可恢复。

---

## D010 冷启动保留上一份索引缓存

**背景**：进程内 `refresh` 已不会清空上一份 complete 快照，但扫描结果原先只在内存，冷启动必然空列表 + 全量重扫，AllFiles 下很慢。

**决定**：将上一份 `complete` 的 `IndexSnapshot` 落到 `filesDir/index/last_snapshot.json`（schema `cacheVersion=1`）。启动时 `hydrate` 后立刻展示，再 `refresh`；扫完替换内存并覆盖缓存。缓存 `accessLevel` 高于当前授权时弃用（避免 Media 下闪出 `.nomedia`）。不做增量扫描、不引入 Room。

**代价**：短暂展示陈旧结果；大库 JSON 读写有 IO 成本。需要增量或更快格式时另开阶段。

**回滚**：去掉 `SnapshotCache` 接线，Repository 回到纯内存。

---

## D009 CI 改为 arm64 release 产物，不再打 debug APK

**背景**：任务书最初把 `rewrite.yml` 固定为 `:next:assembleDebug :next:testDebugUnitTest`。重写分支需要可下载的 arm64 release 安装包，debug APK 对验证与分发没有价值。

**决定**：`rewrite.yml` 改为跑 `:next:testDebugUnitTest` + `:next:assembleRelease -PABI_SPLITS=true -PABI_TARGET=arm64-v8a`，校验包名为 `org.fossify.gallery.next` 且原生库仅为 `arm64-v8a`，并上传 APK 与 R8 mapping artifact。不新建第二个 workflow。签名优先用仓库 secrets，否则临时 CI keystore。

**代价**：CI 比只编 debug 更慢；临时签名包不能覆盖正式证书安装的版本。任务书第 9 条的字面 CI 命令作废，以本决定与 `AGENT.md` 为准。

**回滚**：把 workflow 命令改回 `assembleDebug` 并去掉 artifact 步骤。

---

## D008 Release minify 强制 compose-group-mapping 2.3.10

**背景**：`:next:assembleRelease` 在 AGP 9.3.1 下会跑 `produceReleaseComposeMapping`，它请求 `org.jetbrains.kotlin:compose-group-mapping:2.2.10`。该坐标从未发布；仓库 Kotlin 是 2.3.10，Maven 上有对应的 `2.3.10`。

**决定**：在 `next/build.gradle.kts` 对所有 configuration `force("org.jetbrains.kotlin:compose-group-mapping:2.3.10")`。arm64 仍通过 `-PABI_SPLITS=true -PABI_TARGET=arm64-v8a` 拆分，与旧 `app` 的用法对齐。

**代价**：若日后 AGP 改用正确版本，这行 force 变成多余的钉死，需要再核对一次。

**回滚**：删掉 `resolutionStrategy.force`；若 AGP 仍要 2.2.10，只能关 minify 或等上游修复。

---

## D011 阶段 5 解码范围

**背景**：任务书要求 GIF/APNG/动态 WebP/AVIF/JPEG XL/SVG/RAW/HEIC/Ultra HDR/宽色域。本阶段引入 catalog 已有坐标的解码库，并追加 `exifinterface`、`media3-ui`、`vectordrawable-animated`、`jxl-coder`。

**决定**：
- RAW 先走平台 `BitmapFactory`；解不出则该页失败，不另引专用 RAW SDK。
- JPEG XL 优先平台解码，失败则该页失败（避免强依赖不稳定的 native API 形状）。
- Ultra HDR / 宽色域跟随位图自带色彩空间；无 gainmap 时显示基础图不算失败。

**代价**：部分 RAW/JXL 文件在部分设备上只能看到失败页；左右滑动不受影响。

**回滚**：去掉对应依赖与 `DecodeKind` 分支即可。

---

## D012 回收站使用契约字面包名路径

**背景**：debug 的 applicationId 是 `org.fossify.gallery.next.debug`，而契约回收站根是 `Android/media/org.fossify.gallery.next/recycle`。若按运行时 `packageName` 会偏离契约，且 release/debug 回收站分裂。

**决定**：始终使用契约字面路径。写入依赖 `AllFiles` 或对该目录可写；不可写时 `applyChange` 返回中文失败，不静默改路径。

**代价**：debug 包在未授予所有文件访问时可能无法写入回收站。

**回滚**：若改为 `getExternalMediaDirs()`，需同步改契约并迁移已有回收站文件。

---

## D013 加载优先级只保留阶段 2 扫描

**背景**：阶段 11 要把加载优先级做成设置，默认必须是阶段 2 的扫描。旧应用还有另外两档：速度（即使有所有文件权限也只读 MediaStore）和准确（同一路径上让文件系统的 mime、拍摄时间盖过 MediaStore）。

**决定**：设置里只保存并执行 `phase2`。`scanForLoadPriority` 在这一档调用 `scanIndex`，结果与直接调用相同。速度档会丢掉仅存在于文件系统的条目，包括 `.nomedia` 下的文件。准确档会改掉合并后的 mime 和拍摄时间。单测能证明这两档和阶段 2 不一样，不能证明它们不改变默认结果，所以不把它们放进可选值。文件里如果写了别的字符串，读出来仍是 `phase2`。

**代价**：设置页不能切换加载方式。以后要加档，必须先有单测证明条目、mime 和拍摄时间与 `scanIndex` 一致。

**回滚**：去掉这个设置即可。扫描入口本来就是 `scanIndex`。

---

## D014 图片编辑器用平台位图，不追加编辑库

**背景**：阶段 12 要滤镜、裁剪、旋转、改尺寸、翻转、画笔、马赛克、模糊和撤销，并且另存或覆盖后 EXIF 还在、方向不错。catalog 里已有旧应用的 `android-image-cropper` 和 `androidphotofilters`（含 native `NativeImageProcessor`），但 `:next` 还没用它们。

**决定**：不追加依赖。滤镜用 `ColorMatrix`，裁剪用归一化矩形，马赛克和模糊用 `Canvas` 像素化与盒式模糊。打开时按 EXIF `Orientation` 把像素摆正，保存时该标签写成 `1`，其余非尺寸 EXIF 用 `mergeExifForSave` 写回。工作图最长边 2048，撤销最多留 3 张，避免把整张原图像素和多份历史同时放在内存里。

**代价**：导出的是最长边 2048 的图，不是第二次按原分辨率重放。原始 `Orientation` 数字不会原样留在文件里；方向靠摆正后的像素加上 `Orientation=1` 保持。非常大的图在编辑器里会比原文件小。

**回滚**：若要原分辨率导出，去掉 `EDITOR_MAX_EDGE` 并在保存时从原文件重放操作；那会重新引入内存风险。

---

## D014 阶段 13 改正式包名但不合并 main

**背景**：任务书要求 applicationId 改回 `org.fossify.gallery`、versionCode > 30，且合并 `main` 必须由用户当次明确要求。本分支无 `app/`（D002），直接合并会从 `main` 工作树删掉旧应用。

**决定**：
1. `:next` 的 `applicationId` 改为读 `gradle.properties` 的 `APP_ID=org.fossify.gallery`；`namespace` 仍为 `org.fossify.gallery.next`。debug 后缀 `.debug` 保留，以便与旧安装并存调试。
2. `VERSION_CODE=31`、`VERSION_NAME=1.15.0`；`:next` 从根属性读取。
3. `rewrite.yml` 仍是唯一 CI；校验包名改为 `org.fossify.gallery`。不新建第二个 workflow。
4. **不合并 `main`**。合并策略待用户拍板：合并前从 `main` 恢复 `app/`，或仅发版 `:next` 并保留 `main` 历史中的 `app/`（D007）。
5. 回收站路径仍按契约留在 `Android/media/org.fossify.gallery.next/recycle`（D012），不随 applicationId 改名。

**代价**：正式包与 `main` 上旧应用同 applicationId，不能并列安装 release；debug 仍是 `.debug`。未合并前商店/正式渠道仍以分支 APK 为准。

**回滚**：把 `APP_ID` / `applicationId` 改回 `org.fossify.gallery.next`，`VERSION_CODE` 退回 30，CI grep 改回 `.next`。

---

## D015 查看器手势与收尾用观测数值独立实现

**背景**：查看器关闭阈值是裸像素（`160px` / `1800px/s`），收尾用未具名的默认 `spring()`，捏合不能低于 fit。参考相册上能观测到的时间常数、归一化距离和缓动锚点，可以校正密度漂移，但不能把任何专有源码、XML 或 Lottie 写进仓库（GPL-3.0）。

**决定**（行为观测所得，独立实现，不是代码引用）：
1. 下滑关闭：`p = clamp01(hypot(tx, ty) / 60dp)`，`scale = 1-0.15p`，chrome/scrim = `1-p`，圆角 `8dp * p`。进入手势需越过系统 `touchSlop` 且 `|dy| > |dx|`；进入后 tx/ty 1:1 累积，`ty >= 0`。上滑仍开详情；详情必须先回到 0 才能关闭。视频页不加下滑关闭。
2. **提交条件是 `p >= 0.5`（约 30dp）**，速度不决定是否关闭。这是相对旧 `160px` 阈值的有意产品改动。`|v| > 150dp/s` 用快曲线 CubicBezier(0.042, 0.194, 0.282, 1)，否则（含相等）用慢曲线 (0.402, 0.003, 0.198, 0.998)。`150dp/s` 在 density 3 下等于观测到的 `450px/s`；换算放在 UI 边，纯函数吃 px。
3. 手指提交的关闭飞向格子：150ms + 上述曲线。取消/恢复只要 150ms，不飞格子。下滑过程中第二指按下：取消并 150ms 回 fit。非手势关闭（系统返回、按钮）仍用 320ms `MediaSharedEasing`。预测性返回公式不变（`1-0.10p`、28dp、`width/20-8dp`）。
4. 捏合：跨度变化超过 `touchSlop` 才缩放。fit 且允许关闭 → 捏小关闭，`chrome = 1-clamp01((1-scale)/0.35)`，`chrome <= 0.5` 提交。fit 且禁止关闭 → 忽略捏小。已放大后跨度任一方向 → `stepScale`，边界 0.7..8，越界增量丢弃不夹紧；抬手 `scale<1` 则 300ms 回 fit。捏合关闭只从 rest/fit 出发，低于 1 再回弹只在已经放大之后，两条路径不竞争。无旋转累积，无 1.25 overshoot。缩放上限保持 8，双击保持 Fossify 1:1。
5. 已放大抬手：速度 ≥ 系统 min fling → `durationMs = |v|*0.25`、`distancePx = |v|*0.25`、缓动 `1-(1-t)^2`，然后硬夹紧。近零速度 → 165ms 同缓动夹紧平移。双击 / 1:1 / 缩回 1 → 300ms 同缓动。橡皮筋只留在跟手平移。详情 sheet 仍用 `DampingRatioNoBouncy` + `StiffnessMedium` 弹簧，不改成 150ms。

**代价**：关闭比旧 160px 更早触发；高密度设备不再比低密度更敏感。手势关闭时钟与共享元素打开时钟分离。

**回滚**：恢复 `SWIPE_DISMISS_DISTANCE_PX` / 速度提交，以及默认 `spring()` 收尾。

---

## D016 查看器飞行改为完整展示，共享边界只切换可见性

**背景**：退场矩形从正方形裁切插到照片比例，横图和竖图在飞行中被裁掉。视频页把 `fillMaxSize` 和飞行 `size` 串在同一个节点上，暂停时又停在播放器而不是封面。文件夹返回时离开的那一层被灌成全部内容。共享元素如果再播一遍 bounds，会和手写 `flightRect` 叠成两段动画。

**决定**：
1. 手写 `flightRect` 全程保持照片宽高比，在格子内的 contain 矩形和 fit 矩形之间做中心与缩放插值。飞行中绘制完整图片（Fit）。落到格子后由网格 `ContentScale.Crop` 缩略图接手。
2. 下滑和预见性返回的缩放轴都是照片 fit 中心。边缘横移和圆角仍各自保留。提交从手指当前矩形继续，并把速度送进 150ms 收尾。
3. 视频飞行用子节点的 `offset + size`，不用 `fillMaxSize.then(size)`。尺寸来自元数据或播放器 `videoSize`。`closing` 或飞行矩形存在时 `playback = false`，退场走封面缩略图。
4. `MediaSharedElement` 的 shared bounds 保持 `snap()`，只交换格子和查看器谁可见。滑动过程中不把 shared key 绑在正在移动的页上。
5. 每个导航层按自己的 `contentKey` 取浏览结果。相册等内容键为空时不再退回 `ALL_CONTENT_KEY`。

**代价**：飞行开始时照片比正方形格子更小（留出完整画面），最后一帧才交给裁切缩略图。手势收尾仍是 150ms 曲线，速度只让起步更快，不改变是否关闭。

**回滚**：恢复按比例裁切的 `flightRect`，视频退场继续用播放器，以及离开文件夹时回退到全部内容。

---

## D017 文件夹层级过渡对齐 Material 3 Horizontal Shared Axis

**背景**：文件夹退出首页的自定义 shared-axis（250ms tween、width/6 与 width/12）手感生硬。用户选定方案 C：采用 Material 3 `HorizontalSharedAxisNavigationTransitions`。该 API 在 `material3:1.6.0-alpha01+`，而 AGENT / D001 钉死 `1.5.0` 且禁止改已有版本号；完整接入还要 `DeferredAnimatedContent` + `NavigationEvent`，会重写现有 `PredictiveBackDestinationLayers` 的 movable underlay。

**决定**：
1. 在 `ShellMotion` 复刻 1.6 源码中的 forward/backward `ContentTransform`：slide 比例 `0.2`、默认 spring、fade `90ms` + delay `50ms` + `LinearEasing`；backward 的 `targetContentZIndex = -10`。
2. 层级预见性返回缩放从 `1-0.10p` 改为 `1-0.15p`，与同文件 `ScaleProgressMultiplier` 一致。查看器全屏 surface 仍用 `0.10`。
3. 不升 `material3` 版本；手势阶段仍用现有 `PredictiveBackDismissBox`，提交后继续 snap，避免 underlay 叠两层网格。

**代价**：官方 `predictiveBackTransform` / `MutableContentTransform` 未直接调用；若日后升到 1.6 稳定版，应改为依赖 API 并删掉本地常量副本。

**回滚**：恢复 Hierarchical 的 `sharedAxis(enter=6, exit=12)` 与 `predictiveDismissScale` 的 `0.10`。

---

## D018 文件夹返回去叠影（保留 M3 shared-axis）

**背景**：D017 的 shared-axis 后退淡出与预测返回 commit 整页 `alpha→0`，在录屏里造成 Gallery/WeChat 双边标题与网格半透明叠影；系统返回键还会空跑 140ms 再硬切。用户选定方案 B：保留 M3 水平 shared-axis 与预测卡片模型，只修叠影/淡出/收尾，不做谷歌相册封面容器变形。

**决定**：
1. `horizontalSharedAxisTransform` 后退 exit 去掉 `fadeOut`，离开页保持不透明滑出；前进仍带短 fade。
2. 手势 commit：`progress` 收到 1 后不再 `dismissAlpha→0`，靠 85% 卡片四周空隙露出父页，然后 `snap` 卸层。
3. 无手势采样的按钮返回：立即 `onDismiss`，不做不可见的 140ms settle。
4. `ContentGridScreen` / `FolderListHome` 根容器铺 `surface`，减少滑移空隙透底闪一下。

**代价**：后退不完全等同官方 M3 fade；手势松手比「淡出卡片」更干脆。仍不会飞回相册封面格子。

**回滚**：后退 exit 加回 `fadeOut(HorizontalSharedAxisFade)`；commit 恢复 120ms `dismissAlpha→0`；按钮返回恢复 `progress.animateTo(1f, PredictiveBackSettle)`。

---

## D019 层级过渡改为整幅推入/推出 + 视差

**背景**：D018 去掉后退 exit 的 `fadeOut` 后，最新 Actions 产物里后退变成「整屏只右移 20%、左侧露出 20% 父页、最后一帧硬切补齐剩下 80%」。逐帧实测（576×1280、30fps）：第 136–155 帧位移共 128px（22% 屏宽），第 152–154 帧相邻帧差异只有 3.37/1.62/1.35（几乎静止），第 155 帧跳到 56.96 后归零。`Gallery` 与 `← Screenshots` 两行标题并排出现，是父页左侧 20% 被露出，不是 alpha 叠影。

根因：M3 shared-axis 的位移只是给淡出提供方向感，位移本身不负责揭示父页。拿掉淡出后，离开页没有任何「消失」的手段，只能靠卸载那一帧补齐。

**决定**：
1. `horizontalSharedAxisTransform` 改为 `hierarchicalPushTransform`：前景页整幅（`1.0` 宽）滑走或滑入且全程不透明，后景页按 `HIERARCHICAL_PARALLAX_FRACTION = 0.25` 视差跟随。两个方向都不再淡出，叠影与硬切同时消失。
2. 进出统一用 `tween(320, CubicBezierEasing(0.2, 0, 0, 1))`。原先前台用 Compose 默认 spring（约 300ms）而后台淡入 90+50ms，导致末段约 160ms 凝固。
3. z 序改成「谁在前谁在上」：forward `targetContentZIndex = 1`，backward `-1`。删除 `HORIZONTAL_SHARED_AXIS_SLIDE_FRACTION` / `HORIZONTAL_SHARED_AXIS_BACKWARD_EXIT_OPAQUE`（后者除测试外无人读取）与 `scaleOut(targetScale = 1f)` 占位。
4. 几何约束进 `ShellMotionTest`：`w - p(1-t)w >= tw` 对任意 `p <= 1` 成立，两页之间不会露底色。

**代价**：位移量远大于 M3（`1.0` vs `0.2` 屏宽），层级切换更重，不再等同 M3 shared-axis；手势返回仍是预测卡片 + snap，与按钮返回两种观感，本轮未统一。

**回滚**：`hierarchicalPushTransform` 恢复 0.2 位移 + `fadeOut(90/50)`，backward `targetContentZIndex` 恢复 `-10`。

---

## D020 查看器 fling 位移改为速度平方（推翻 D015 第 5 条）

**背景**：D015 第 5 条把已放大抬手的收尾位移写成 `distancePx = |v|*0.25`（线性）。对齐文档（`复刻交接文档.md` §6.3 与 §14.2 修正记录第 1 条）给出的是**平方**：`disp(px) = v²/8000`，推导为 `v' = v/2000`、`dur = |v'|/0.002`、`disp = v'·dur = v'²/0.002`。两者只在 `v=2000px/s` 处巧合重合（都是 500px），其余速度全部偏离：500→线性 125px / 平方 31px（差 4 倍），4000→线性 1000px / 平方 2000px（差一半）。线性模型的物理含义是"平均速度恒为 1000px/s"，慢甩滑太远、快甩滑不到位。

**决定**：
1. `flingDistancePx` 改为 `v*v/8000`（`ViewerFling.kt`）；`flingDurationMs` 保持线性 `0.25·v` 不变（文档时长公式本就是线性）。
2. 同步重写 `ViewerFlingTest` 的预期为文档 §6.3 金值表（500/1000/2000/4000 → 31/125/500/2000 px）。注意文档表里 500 行的 "31" 是 `31.25` 的显示舍入，测试断言精确公式值 `31.25`，注释说明舍入来源。
3. 补一条"线性减速判据"断言：`distance/duration×1000 == v/2`（平方位移 + 线性时长必须同时满足恒定减速度，否则曲线不是线性减速）。

**代价**：
- D015 第 5 条的 `distancePx = |v|*0.25` 作废，改为平方；`durationMs = |v|*0.25` 仍成立。
- 高速下位移显著变大（4000px/s 从 1000px 升到 2000px），会被 `clampPanOffset` 硬夹紧，观感从"慢慢停下"变成"冲出去再突然停"。这是文档原行为，但与本仓库的橡皮筋平移收尾风格不一致（见风险 R7）。
- 与 D015 保留的"橡皮筋跟手平移"叠加后，可能出现"先弹回再甩出"的手感，需真机确认。

**回滚**：`flingDistancePx` 改回 `abs(v)*0.25f`，并恢复 `ViewerFlingTest` 的线性预期。

---

## D021 缩略图/网格圆角改为 16dp，容器保留 8dp

**背景**：对齐文档 §4.1（`RoundedCornerImageView` 16dp、`photos_theme_rounded_corner_radius`）与 §13（`photos_theme_padding` 16dp）。原实现缩略图/网格/封面统一 8dp（Fossify 旧 8dp 家族）。`THUMB_CORNER_DP`（A1 已 token 化，`ViewerPose.kt`）是缩略图、网格单元、列表行、相册封面、查看器飞行矩形的单一来源。

**决定**：
1. `THUMB_CORNER_DP` 从 8 改为 16；`CELL_CORNER_DP` 是其别名，查看器打开/关闭飞行的 `clipRadius` 随之同步 16，飞行落格圆角与网格一致，不会跳变。
2. **容器 chrome 保持 8dp 家族不动**：底部药丸（22/28dp）、搜索 FAB（圆形）、卡片与列表容器不归此 token 管。这是"缩略图用 16、容器用 8"的分层规则，避免全局视觉换脸影响既有容器。
3. 网格内边距 8dp 暂不改（§13 的 16dp 内边距属 P0-3 的内边距部分，单独评估，避免与圆角混在一个提交里）。

**代价**：
- 缩略图更圆，与 Fossify 旧 8dp 观感不同；4 列小格子上 16dp 视觉偏圆，需在 2/3/4/5/6 列各确认。
- 方形格子 contain 留白更明显，关闭飞行末帧"裁切缩略图接手"可能更跳，需真机确认（无设备时记入待验证）。
- 内边距仍未对齐文档 16dp，属于遗留差距。

**回滚**：`THUMB_CORNER_DP` 改回 `8f`。

---

## D022 详情面板吸附改用 225ms/fmk，锚点与速度阈值入纯函数

**背景**：D015 第 5 条写"详情 sheet 仍用 `DampingRatioNoBouncy` + `StiffnessMedium` 弹簧，不改成 150ms"。对齐文档 §8 明确面板吸附是 **225ms + `fmk`** 曲线（`fmk` = `(0.042, 0.194, 0.282, 1)`，与本仓库 `FastSettleBezier` 逐位相同），速度阈值 **10px/s**，收起锚点竖屏 16:9、横屏 h/3，展开锚点 `min(l, parentH − viewH)`。D015 的 spring 是"不改成 150ms"的占位结论，未对齐文档的 225ms/fmk 数值。

**决定**：
1. 面板吸附动画从 `spring(NoBouncy, Medium)` 改为 `tween(225, FastDismissEasing)`（`fmk`），`openDetailsSheet` 与 `settleVerticalDrag` 两处。
2. 新增纯函数（`PanClamp.kt`）：`collapsedSheetTopPx`（16:9 / h·0.3333）、`expandedSheetTopPx`（min）、`settleSheetTarget`（10px/s 速度阈值按方向吸附、否则按 fraction）。常量 `DETAILS_SHEET_VELOCITY_THRESHOLD_PX=10f`、`DETAILS_SHEET_SETTLE_MS=225`。
3. **速度接线留待后续**：当前手势层 `onFitDragEnd` 不暴露 fling 速度，`settleDetailsSheetFraction`（25% 比例阈值）仍作为 `settleVerticalDrag` 的实际判定，`settleSheetTarget` 暂未被 UI 调用。要真正用上 10px/s，需改 `ViewerGesture` 暴露抬手速度，属下一轮（与 P1-2 嵌套滚动一起做）。

**代价**：
- D015 第 5 条的"仍用 spring"作废，改为 225ms/fmk。手感差异：`fmk` 首段斜率 ≈4.6，松手即接近最大速度；spring 从 0 加速前 50ms 偏软。
- 面板与下滑关闭的接续顺序未变（D015 第 1 条"先回 0 才能关闭"仍成立）。
- 速度阈值 10px/s 尚未生效，是已知残留差距（见 P1-1 未完成部分）。

**回滚**：`openDetailsSheet`/`settleVerticalDrag` 的 `tween(225, FastDismissEasing)` 改回 `spring(NoBouncy, Medium)`。

---

## D023 缩放上界改为 10×，双击维持 1:1

**背景**：对齐文档 §6.2「上界 `10×base`」；§6.4「双击固定 `postScale(5,5)`」。当前 `PINCH_MAX_SCALE = 8f`，双击走 Fossify 1:1 或最低 2×（D015 保留的产品取舍）。

**决定**：
1. `PINCH_MAX_SCALE` 8→10，`doubleTapTargetScale` 与 1:1 缩放的 `coerceIn(1f, 8f)` 三处同步改 10。
2. **双击维持 Fossify 1:1，不改 5×**：5× 会推翻 D015 保留的 1:1 语义，且 2048 解码上限下 1:1 往往 <8×，5× 的实际可达性低、收益与产品取舍不成比例。这是有意的产品分歧，写入本文。

**代价**：
- 10× 只在超大图上可达（2048 解码上限下 1:1 常 <8×），实际视觉差异小。
- 双击 5× 仍是文档与实现的已知分歧。

**回滚**：`PINCH_MAX_SCALE` 改回 `8f`，三处 `coerceIn` 恢复 `8f`。

---

## D024 详情面板接速度阈值与嵌套滚动（收尾 P1-1 + P1-2）

**背景**：D022 已把面板吸附改成 225ms/fmk 并写好 `settleSheetTarget`（10px/s）纯函数，但速度未接 UI（`onFitDragEnd` 无速度参数）；面板内容 `verticalScroll` 与面板位移解耦，滚到底再上推不收面板。

**决定**：
1. `onFitDragEnd` 签名从 `() -> Unit` 改为 `(Float) -> Unit`，`ImagePage` 抬手时把 `tracker.calculateVelocity()` 的速度传入；`settleVerticalDrag(velocity)` 用 `settleSheetTarget(velocity, fraction)` 取代 `settleDetailsSheetFraction`（25% 比例）。`onDragCancel`/`onFitDragCancel` 用 `settleSheetTarget(0f, fraction)`（速度视为 0，50% 比例），与吸附口径统一。
2. 面板内容 `verticalScroll` 加 `nestedScroll`：`onPostScroll` 里内容滚不动时，剩余上滑量经 `nestedScrollChain` 转给 `applyDismissDrag`，实现「内容 → 面板 → 关闭」三段接续。
3. 面板拖拽把手（28dp handle）的 `onDragEnd` 保持不传速度（`settleVerticalDrag()` 默认 0f 走 fraction 吸附），因为把手拖动通常低速。

**代价**：
- `settleDetailsSheetFraction`（25% 比例阈值）不再被 UI 调用，仅保留函数本体（可能有测试引用）。
- 手势层签名变更：`ImagePage` 的 `onFitDragEnd` 类型变化，任何调用方需同步。
- 嵌套滚动与 `detectVerticalDragGestures` 可能争抢事件，需真机确认「内容滚到底再上推」能顺滑接续，不出现"两处都不动"。

**回滚**：`onFitDragEnd` 恢复 `() -> Unit`，`settleVerticalDrag` 恢复 `settleDetailsSheetFraction`，移除 `nestedScroll` 接线。

---

## D025 Ken Burns 作为第 4 种幻灯片动画（扩展，非严格对齐）

**背景**：文档 §11.1「引导 Ken Burns：10s，AccelerateDecelerate，scale 1.0↔1.1，随机 pivot」描述的是**引导页**（`daydream.DreamViewFlipper`）的动效，不是幻灯片。本应用没有引导页，但有幻灯片（`SlideshowAnimation { None, Slide, Fade }`）。

**决定**：
1. 把 Ken Burns 作为第 4 种幻灯片动画加入（`SlideshowAnimation.KenBurns`），默认值仍是 `Fade`，不改老用户行为。
2. 曲线按文档复刻：10s 一轮三角波（前半程 1.0→1.1、后半程回到 1.0），经 `accelerateDecelerate` 平滑两端。
3. pivot 由 `kenBurnsPivot(seed)` 生成，**收敛在中间 60% 区域**（0.2..0.8）。文档只说"随机 pivot"，未给范围；贴边会让 1.1 倍缩放露出空边，所以收窄。
4. 每次换页重掷 seed；用 `graphicsLayer` 驱动，不触发重组。
5. 与手势互斥：`kenBurnsActive` 要求 `!pageZoomed && !closing`，用户一旦缩放即停止。

**代价**：
- 这是**功能扩展**而非严格对齐——文档的 Ken Burns 属于引导页，用它做幻灯片是我们的复用决定。
- 10s 一轮与幻灯片停留间隔（默认 3s，可 1–60s）不同步：图为 3s 间隔时，每页只走完 Ken Burns 的 30%。可选择把间隔拉到 10s 才看到完整推拉。
- 缩放作用于整个页面容器（含角标），不是只缩放照片；幻灯片期间 chrome 已隐藏，实际影响很小。

**回滚**：移除 `KenBurns` 枚举值、`kenBurnsScale`/`kenBurnsPivot`、`pageModifier` 的 Ken Burns 分支与设置项。老值读取有 `getOrDefault(Fade)` 兜底，删枚举后旧设置自动回落。

---

## D026 文件夹退出改为谷歌相册式卡片淡出（推翻 D017–D019 的推入模型）

**背景**：用户用最新 Actions 产物与谷歌相册逐帧对比。录屏前两次实际是「预测返回手势缩到 85% → 弹回 → 点顶栏箭头」，箭头走 `hierarchicalPushTransform`：父页左移 25%、子页右移 100%、直角、全程不透明、底栏固定。谷歌后两次是侧滑手势停在 90%，松手后约 180ms 卡片淡出，父页静止，只有约 8% 黑色遮罩。结论：不是曲线/时长问题，而是运动模型和层级都不对。

**决定**：
1. 层级退出统一为卡片：`scale 1→0.90`、`translationX = width/20 − 8dp`、`corner 0→28dp`、提交后 `alpha 1→0`（160ms settle + 180ms fade），父页不动。
2. 箭头与手势共用同一个 `HierarchicalDismissController`；箭头不再直接 `navigateUpFromDestination()`，而是驱动同一张卡片的 settle + fade，最后用 `snap` 换页。
3. 卡片下面加 `0.08 × progress × cardAlpha` 的 scrim，随卡片一起淡出，避免最后一帧从暗到亮硬跳。
4. 底栏从 `Scaffold` 的 `bottomBar` 改为「父页 / 底栏 / 卡片」三层中的中间层：底栏属于父页，卡片盖住它，卡片缩小时自然露出；底栏只保留一个组合槽位，用 zIndex 切换「卡片盖住」或「浮在页面上」，避免开关文件夹时重建。主页面仍按实测底栏高度留出底部 inset，顶部 inset 用 `statusBarsPadding()` 接替原 `Scaffold` 的 `innerPadding`。
5. 进入改为 `fadeIn(220ms) + scaleIn(0.92→1, 280ms)`，父页不淡出、不横移，和退出同一张卡片的观感对齐。
6. 删除未接线的 `predictiveDismissAlpha` / `PREDICTIVE_COMMIT_FADES_FOREGROUND`，测试改为断言 0.90、scrim 与 `usesCardExit()`。

**代价**：
- 仍是单 Activity 内的自绘卡片，不是系统跨 Activity 动画；进入阶段没有逐帧圆角（只有退出有）。
- 底栏从 Scaffold 改为覆盖层，主页面底部 inset 依赖一次测量；首帧可能有一帧未留白。
- `hierarchicalPushTransform(forward=false)` 保留为「没有卡片层时」的兜底；正常路径不再走它。
- 手势拖动阶段仍保持不透明（避免叠影），淡出只发生在松手后。

**回滚**：恢复 D019 的 `hierarchicalPushTransform` 双向、`predictiveDismissScale` 的 0.15、移除 controller/scrim/底栏三层，测试恢复 0.85/0.98。

---

## D027 去掉自选封面、相机快捷入口与幻灯片

**背景**：产品裁剪。相册自选封面、动态「相机」快捷方式 / `OPEN_CAMERA`、以及查看器幻灯片不再需要；旧覆盖值还会干扰自动封面。

**决定**：
1. `FolderUserRecord` 去掉 `coverOverride`；相册长按菜单与选择对话框删除；展示与小部件只读扫描自动封面（`modifiedAt` 最新媒体）。旧 JSON 里的 `coverOverride` 因 `ignoreUnknownKeys` 被忽略，下次写入不再带出。
2. 删除 `OPEN_CAMERA` intent-filter、动态快捷方式发布与打开系统相机代码；启动时 `removeAllDynamicShortcuts()`，清掉已发布的「相机」。
3. 删除幻灯片入口、设置、`SlideshowConfig` / 步进逻辑、Ken Burns 相关工具与偏好键读写。

**代价**：
- 契约相对阶段 3/5/10 原文收窄（见 `docs/contracts.md` 同步更新）。
- DataStore 里残留的 `slide_*` 键保留但不读；用户表里旧 `coverOverride` 字段被忽略。
- 已固定到启动器的「相机」快捷方式需依赖动态快捷方式清理；个别启动器缓存可能延迟消失。

**回滚**：从本提交前恢复封面覆盖字段与读写、相机入口、幻灯片会话与设置。

---

## D028 查看器不能再捏到比适应屏幕更小

**背景**：D015 允许双指缩到 0.7，并在适应屏幕时继续捏小来关闭查看器。产品改为：适应屏幕是下限。

**决定**：
1. `PINCH_MIN_SCALE` 改为 1。小于 1 的捏合增量整段丢弃，不夹紧。上限仍是 10。
2. 适应屏幕（从没放大，或放大后已经回到适应屏幕）上继续捏小：图片不动，查看器不关闭。下滑关闭仍由设置开关决定。
3. 双击放大目标不变（1:1 明显大于适应屏幕时用 1:1，否则 2 倍）。放大后双击，不论这次放大来自双击还是双指，都用同一段 300ms `decelerate` 回到适应屏幕。这段动画与双指抬手后缩回适应屏幕的动画相同。设置关掉双击或双指后，对应手势不再缩放。1:1 按钮保留。
4. 马赛克和模糊涂抹时不再画颜色笔迹，笔迹直接采样像素化或模糊后的图。

**代价**：不能再靠捏合关闭查看器。D015 第 4 条的捏合关闭和 0.7 下限作废。

**回滚**：`PINCH_MIN_SCALE` 改回 0.7，并恢复 `PinchDismiss`。

---

---

## D029 查看器双击居中、平移夹紧按屏幕、回 fit 归零；导航 snap 只锁一段

**背景**：用 Actions 最新产物逐帧比对录屏后发现三处偏差：双击只把点击处钉在手指下（1:1 时贴边），放大后双击常常回不到精确 fit；捏合回到“看起来是适应屏幕”时仍留着 1.03–1.1× 的缩放和偏移；最左 tab 的返回过渡偶发一帧跳变。定位结论写在当次报告里，这里只记决定。

**决定**：
1. 双击改为**居中**：`offsetCenteringFocal` 把点击的内容点移到屏幕中心，再用 `clampPanOffset` 夹紧。捏合仍用 `offsetAfterZoomAbout`（内容跟在手指之间）。缩放倍率仍按 D023：1:1 明显大于 fit 时用 1:1，否则 2×。
2. 平移夹紧的 `viewWidthPx/viewHeightPx` 改为**可见页面**（`viewSize`），不再是 fit 矩形。留白轴在图像短于屏幕时可用平移量为 0；旧算法会给出 `fit × (s − 1) / 2`，并把这个偏移保留到松手之后。
3. 松手时只要 `scale ≤ ZOOM_SETTLE_SCALE`（1.02）且姿态不是精确 fit，就补一段 300ms 回 fit。`classifyViewerRelease` 返回 `None` 的分支也覆盖：否则 1.00–1.02 之间既捏不回去（`Ignore`）也不会回弹，成为死区。
4. 双击时间窗从**第一次抬手**起算（`SystemClock.uptimeMillis()`），与平台 `detectTapGestures` 一致；旧实现从第一次按下起算，第一次按压的时长会吃掉 300ms 预算。
5. `PredictiveBackDestinationLayers` 的 `snapEnds` 只在“目的地仍等于它锁存的目标”时有效；`destination` 一旦离开就清空。旧实现只写不清，之后同对目的地的过渡会被强制 Snap，表现为没有动画或动画末尾一跳。

**代价**：
- 双击后点击处不再停在手指下，而是移到屏幕中心；贴近图像边缘时受夹紧限制，只能尽量靠中。
- 1:1 仍按**文件**尺寸计算，而查看器解码上限是 2048（`DecodedMedia`）。本录屏里 3456×5184 的图双击目标 6×，实际是 1.7× 上采样，仍然偏软。这不属于本次三问题的根因，留作后续单独处理（要么按解码尺寸算 1:1，要么放宽解码上限）。
- 详情面板上滑到 100% 全屏（`settleSheetTarget` 可返回 1）与下滑关闭时背景层先透明，本次未动。

**回滚**：恢复 `offsetAfterZoomAbout` 作为双击目标、恢复四处 `clampPanOffset/rubberBandPanOffset` 的 `box` 尺寸、删除 `None` 分支的回 fit、`lastTapTime = now`，并移除 `snapEnds` 的清理 SideEffect。

---

## D030 捏合松手在 1.0–1.25 且无甩动时回 fit（补齐 D029 第 3 条的死区）

**背景**：D029 第 3 条把「松手回 fit」钉在 `ZOOM_SETTLE_SCALE = 1.02`：`ClampPan` 分支只在 `liveScale ≤ 1.02` 时回 fit，否则保持倍率只夹紧平移。逐帧录屏确认，从 3.2× 捏回「看起来是适应屏幕」时，松手常停在 1.03–1.15（照片比默认大一圈、上下留白不对称、左右被裁 27px），这正是人眼判断「已经回到默认」的区间，但没有任何回弹逻辑。`classifyViewerRelease` 的 `scale < 1f → RestoreToFit` 是不可达代码（`PINCH_MIN_SCALE = 1`、`stepScale` 下限 1），`None` 分支只覆盖 `liveScale ≤ 1.02 且 !startedZoomed` 的另一侧，够不到这段。

**决定**：
1. 新增 `FIT_SNAP_SCALE = 1.25f`（`ViewerPose.kt`），新增纯函数 `settleZoomTarget(scale, flingVelocityPxPerSec, minFlingVelocityPxPerSec)`（`PanClamp.kt`）：`scale ≤ FIT_SNAP_SCALE` 且 `|v| < minFling` 时返回 `1f`，否则返回原倍率。这是「松手是否回 fit」的唯一判定点。
2. `ClampPan` 分支把 `liveScale ≤ ZOOM_SETTLE_SCALE` 换成 `settleZoomTarget(liveScale, speed, minFling) == 1f`。1.0–1.25 无甩动 → 300ms 回 `1f, Zero`；1.3 以上 → 保持倍率 + 165ms 夹紧平移。有甩动已由 `classifyViewerRelease` 分流到 `Fling`，不进这里。
3. 阈值取 1.25 且用 `≤`（含边界）：验收表第 3 条要求「捏到 1.0–1.25 松手回 fit」、第 4 条要求「1.3 以上保持」，1.25 归入回 fit、1.3 归入保持，1.25 与 1.3 之间的点不敏感。

**代价**：
- 1.02–1.25 之间松手会弹回 fit，而不是停在当前倍率。这是有意产品修正：这个区间对用户是「已经回到默认」的感知，停在半截反而显得「有偏移」。
- `ZOOM_SETTLE_SCALE = 1.02` 仍用于手势进行中的 `zoomed` 判定与双击 Reset 判定，未改；只改松手后的回 fit 阈值。

**回滚**：删掉 `FIT_SNAP_SCALE` 与 `settleZoomTarget`，`ClampPan` 分支恢复 `if (liveScale <= ZOOM_SETTLE_SCALE)`。

---

## D031 底栏选中态改为插值过渡，同级返回手势开始就切换（修「动画结束后闪一下」）

**背景**：从底栏其它 tab 用返回手势切回最左 Albums 时，页面 SiblingSlide 滑动到位后，底栏选中胶囊在落位后 1–2 帧才「啪」地跳到最左、图标颜色同时翻转。定位：`chromeDestination = if (cardExit && parent != null) parent else destination`，同级 tab（`cardExit=false`）只跟 `destination` 走；返回手势 scrub 期间 `destination` 不变，`onDismiss()` 提交（等 160ms settle）后才变，底栏选中态在这一刻才切换。而 `GalleryChrome` 里选中/未选中是 `FilledTonalIconButton` vs `IconButton` 两种 composable，无任何过渡，硬切造成「啪地跳」。

**决定**：
1. `GalleryChrome` 统一为同一个 `FilledTonalIconButton`，容器色（透明↔secondaryContainer）、内容色、圆角（20dp↔16dp）用 `animateColorAsState` / `animateDpAsState`（200ms），图标 filled/outlined 用 `Crossfade`（200ms）。消除 composable 类型切换导致的重新测量与硬切。
2. `PredictiveBackDestinationLayers` 的 `chromeDestination` 在 `scrubbing && siblingParent != null` 时提前取 `siblingParent`（同级 tab 返回的目标），让胶囊在手势开始就与页面同一段运动渐变，而不是提交后才切。

**代价**：
- 未选中项从 `IconButton` 改为 `FilledTonalIconButton`（透明容器），ripple/尺寸略有差异，视觉上接近原状（圆形无容器）。
- 返回手势 scrub 一开始底栏就切到目标 tab；若手势中途取消（`scrubbing` 回 false），`chromeDestination` 回到 `destination`（仍是旧 tab），胶囊渐变回旧 tab，与手势回弹一致，不闪。
- 点底栏场景（非 scrub）行为不变：`destination` 点击即变，胶囊 200ms 渐变与页面 sharedAxis（250ms）同步。

**回滚**：`GalleryChrome` 恢复 `if (active) FilledTonalIconButton else IconButton`；`chromeDestination` 恢复 `if (cardExit && parent != null) parent else destination`。

---

## D032 抬手动画不再被手势重启取消；tab 切换淡出提前归零（修「双击无反馈」与「旧页闪一帧」）

**背景**：两个现象共用一个根因——抬手之后的那一帧有状态变化把刚启动的动画吃掉。

1. **双击完全没反馈**：`awaitEachGesture` 的 `block()` 返回后调用 `awaitAllPointersUp()`，抬手时它立即返回（源码 `if (!allPointersUp())` 直接跳过等待），循环**立刻再次进入 `block()`**；而 `block()` 第一行原是 `zoomJob[0]?.cancel()`，正好取消抬手刚启动的 300ms 双击/回弹动画。捏合缩到极限时 `stepScale` 已把 scale 压到 1.0，看起来像「缩小修好了」，掩盖了动画其实从未跑完。
2. **底栏切回最左后旧页闪一帧**：`sharedAxis` 的 fade 用了 `shellTween()`（250ms），与 250ms 滑动同长，`fadeOut` 到最后一刻才归零；`AnimatedContent` 收尾移除退出页时，旧 tab 仍带 alpha 残留（或刚布局的一帧），在新区页上闪一帧。D017 原本规定 fade 是 90ms + 50ms delay，当前实现偏离了。

**决定**：
1. `ImagePage` 的 `awaitEachGesture` 把 `zoomJob[0]?.cancel()` 从 `block()` 首行移到 `awaitFirstDown()` 之后：只有新手指真正按下才打断上一段收尾动画，抬手后的动画可以完整播放。
2. `ShellMotion.sharedAxis` 恢复 D017 的 fade 时序：`tween(90ms, delay = 50ms, LinearEasing)`，滑动仍是 250ms `shellTween`。淡出在 140ms 完成，剩余 110ms 两页都稳定（进入页 alpha = 1、退出页 alpha = 0），收尾移除不会闪。

**代价**：
- 双击/回弹动画现在能完整播放；用户在动画期间再次按下仍会打断它（符合「新手指接管」的预期）。
- tab 切换的交叉淡入从 250ms 缩短到 90ms（延迟 50ms 后开始），观感更接近 M3 原版：先保持、快速交叉、再纯滑动；「动画中发白」的正常样式保留。

**回滚**：`zoomJob[0]?.cancel()` 移回 `awaitFirstDown` 之前；`sharedAxis` 的 fade 恢复 `shellTween<Float>()`。

---

## D033 切回最左 tab 时，退出页卸掉的那一帧保持透明

**背景**：D031 修的是底栏胶囊，D032 把 shared-axis 淡出提前到 140ms。真机上闪还在，而且是旧 tab 的页面内容，不是胶囊，也不是白闪。两帧对照：动画中旧页只在右侧露出一条（进入页仍盖着它）；动画结束那一帧旧页以整页、不透明的样子再出现一次。

Compose 1.13 的 `AnimatedContent` 在退出过渡到达 `PostExit` 时卸掉退出子节点。卸掉的那一帧不再套 fade/slide 的 graphics layer，子节点按 alpha 1、位移 0 画。淡出提前结束改变不了这一帧，所以 D032 无效。预测返回提交走的是另一条路：`onDismiss` 把 `destination` 换成最左 tab，`PredictiveBackDismissBox` 的 `resetKey` 把滑动层拆掉，同时 `ExitTransition.None` 的 snap 没有 fade（`PostExit` 默认 alpha 是 1），旧页同样整页露出来。

**决定**：在 `PredictiveBackDestinationLayers` 的 `AnimatedContent` 内容里，只给「正在被 snap 换走的那一页」和「退出过渡已经到 `PostExit` 的那一页」套 `alpha = 0`。进入页和动画进行中的退出页不加这层，避免再给缩略图网格套一层常驻 graphics layer。

**代价**：snap 提交的那一帧不再看到旧页；shared-axis 的 250ms 滑动和 90+50ms 淡出不变。若 PostExit 那一帧本来就该看见退出页的最终位置，现在会直接透明——shared-axis 的最终位置本来就是 alpha 0。

**回滚**：删掉 `AnimatedContent` 内容上的 `snapHandoff` / `exitSettled` 透明层。

---

## D034 设置外壳与主题移植自 MaterialNG

**背景**：设置页原先是一条纵向长列表。外部阶段 5 要求把 MaterialNG 的设置外壳和主题整套搬进相册：分类首页 + 子页、深浅色三档、壁纸/预设/自定义主题色、六种调色板风格、十一项语言；相册自己的浏览/查看/安全/数据放进同一外壳。不搬代理、DNS、路由、订阅业务页。

**决定**：
1. 设置改成首页分类（外观、浏览、查看、安全、数据）加子页；主题色单独一页。导航用设置页内的栈，不另起 Activity。
2. 追加 `material-kolor:4.1.1`（5.0.1 要 Kotlin 2.4，本仓库仍是 2.3.10，不能升）。`ThemeManager` + `NextTheme` 立即按所选深浅色、色源、调色板重绘。壁纸色在 API 31+ 走系统动态色；否则回落预设。
3. `app_settings.json` 仍 schemaVersion=1，新增 `uiModeNight`、`themeColorSource`、`themePaletteStyle`、`customAccentHex`。语言改为 MaterialNG 十一码（`auto` / `en` / `zh-rCN` / …）；读旧值时 `system`→`auto`、`zh`→`zh-rCN`。
4. 日期格式放在外观「显示」组。幻灯片与自选封面不再出现。诊断清除/导出与备份导入导出放在数据页。
5. `ThemeColorUtils` 暂放 `ui/settings`，`AppSettingsStore.normalized()` 复用其校验；这是 userdata→ui 的单向依赖，后续若要严格分层再抽到独立包。

**代价**：界面文案仍以中文 `values/` 为主；选英语等语言会换 locale（日期/方向），但字符串大多仍回落到中文，直到另做翻译资源。

**回滚**：恢复长列表 `SettingsScreen`、去掉主题字段与 `material-kolor`、语言回到 `system`/`zh`。

---

## D035 导入导出改为按类别独立文件

**背景**：外部阶段 6 要求收藏媒体、收藏文件夹和各项设置既能单独导入导出，也能打进同一个 zip。旧阶段 11 的整包（`folders.json` / `favorites.json` / `photo_configs.json` / `locks.json` + DataStore 转储）不再作为用户看到的格式。收藏媒体样例是一行一个绝对路径的纯文本；收藏文件夹样例是 `fossify-gallery-favorite-folders` JSON。设置类没有样例，按主题/语言/底栏/排序/查看器/诊断开关自定字段并在导入时校验。

**决定**：
1. 用户条目：`favorite-media.txt`、`favorite-folders.json`、`settings-appearance.json`、`settings-browse.json`、`settings-content-sort.json`、`settings-viewer.json`、`settings-diagnostics.json`。统一 zip 只是这些文件的容器。
2. 导入按类独立校验与写入；坏文件跳过该类，其它类仍可应用。不导入照片配置、隐藏、排除、锁。
3. `favorites.json` 增加可选 `favorite_folder_added_at` 以便文件夹导出带回 `addedAt`。`app_settings.json` 增加 `diagnosticsEnabled`。
4. 数据页提供「导出全部」「单独导出…」「导入」，以及诊断开关。

**代价**：旧整包 zip 不能再直接导入；需要用户按新格式重新导出。

**回滚**：恢复 `buildUserBackupZip` / `restoreBackup` 与旧设置按钮文案。

---

## D036 预测返回用居中缩放，点按仍走 4% 活动轴

> 第 2、4 条已被 **D039** 推翻：文件夹点按进入不再走 `m3e_activity_*`，改回 in-app 卡片 + M3E 弹簧；`m3e_activity_*` 只剩搜索、编辑器、设置与冷启动文件夹在用。

**背景**：对照 MaterialNG 录屏（576×1280）。点开设置时只有约一帧能看到上一页贴着左缘的一条（约屏宽的 4%），220ms 内收到位，不是大滑。手指预测返回停住时，前景缩到约 0.90、左右各留白约 30px（各约 5%）、圆角，上一页几乎居中露出；松手后卡片在大约 130–180ms 内变透明然后消失。相册把同一段 4% 平移既用于点按，也用于手指进度，所以子页和文件夹的预测返回几乎不动。设置首页进入是 250ms 淡入加 16dp 上移，外层离开再加一段屏高 1/8 的纵向滑出。底栏胶囊按项的固有宽度 48dp 排，实际指示器是 56dp，四项时最后一个图标被圆角裁成一条。

**决定**：
1. 每个 `ShortNavigationBarItem` 固定 56dp。胶囊宽 = 项数 × 56dp + 左右各 8dp。不给工具栏 `fillMaxWidth`。
2. 点按进入和工具栏返回仍是 `m3e_activity_*`：子页 4% / 上一页 1%，220ms。手指按下后改为缩放 1→0.90、圆角 0→28dp、额外平移 0；上一页停在原位。松手先收到 0.90，再 180ms 淡出。
3. 设置首页进入改为同一段活动轴。去掉外层纵向退出，避免和上面这段再叠一次。系统设置 Activity 不再加第二段淡入。
4. 不把点按改成大滑。D026 的照片配置卡片（含 width/20 平移）保持原样，不套回文件夹点按。

**代价**：
- 手指松开后是淡出，不是系统窗口继续滑出屏幕。录屏里淡出大约 130ms，这里用已有的 180ms。
- 设置首页进入时，底下的相册网格不再单独挪 1%（约 6px）。新页自己的 4% 和 0.92 透明度会露出它。
- 文件夹打开仍是活动轴。打开那一帧缩略图可能先空白，那是图层挂上时的旧问题，这次没改。

**回滚**：底栏去掉固定槽宽；`applyActivityShiftFrame` 在手指按下时也走 `activityChildTranslationX`；设置首页恢复 `shellEnter` 和外层纵向退出。

---

## D037 入场飞行一次性执行，拖动条改为滚动条语义

**背景**：`ce4467733` 给查看器加入「缩略图 → 全屏」飞行、把右侧日期拖动条改成常驻后出现两处回归。其一，飞行写在 `LaunchedEffect(fitReady, orientedSize, viewport)` 里，页面在飞行第一帧报告解码尺寸就把该 effect 重启，`animate` 被取消，`liveScrim` 停在 0：全屏层不绘制却仍占满屏并吃点击，表现就是「点图片进不去」。其二，拖动条是一条整屏高、`onSurface` 62% 不透明的 4dp 实心条，没有 thumb；而 `onScrub` 先串行解码最多四行缩略图才 `scrollToItem`，每次拖动又取消上一个 job，于是拖动只更新标签、内容不跟手。

**决定**：
1. 入场飞行改 `LaunchedEffect(Unit)`，一次进入只跑一次；用 `snapshotFlow` + 400ms 上限等待页面报告尺寸，等不到就跳过飞行直接落终态。终态收敛到 `settleOpenFlight()`，并在 `finally` 里执行，取消除外。
2. `requestClose` / `commitDismiss` 的收尾也放进 `finally`，飞行被取消时仍能 `close()`，不让 `closing` 卡死返回键。
3. 拖动条改为「轨道 + 比例 thumb」：thumb 长度 = 可见槽位/总槽位，位置 = 首个可见槽位/可滚动余量；拖动时才加粗到 7dp 并提高对比，静止时是 3dp、`onSurface` 10% 的细轨。日期胶囊由外层包裹测量，不再被压进 76dp 的窄框。
4. `onScrub` 改为先 `scrollToItem`（单独 job，可被下一次拖动取消）再异步预热缩略图（另一个 job），落点按可滚动槽位映射，滑到底即最后一屏在底部。
5. 删除 `groupIndexForScrub`、`flatIndexForScrub`、`lazyIndexForGroup`、`lazyIndexForFlatMedia`、`scrubUsesGroupScale`；新增 `scrubTargetIndex`、`scrubWindow`、`flatIndexForSlot`，三者都是纯函数并配 JVM 单测。

**代价**：
- 日期分组下拖动不再按「组」整段跳，而是按内容比例连续跳；标签仍显示落点所在日，所以分组语义从「跳到某组开头」变成「拖到某天附近」。
- 内容不足一屏（含刚好铺满）时仍不显示拖动条，符合滚动条语义，但旧版「日期分组 > 1 组就显示」的入口没了。

**回滚**：`ViewerScreen` 恢复两段 effect（一段飞行、一段 600ms 兜底）并去掉 `settleOpenFlight`；`ContentGridScreen` 恢复分组/条目两条 scrub 分支与预取在前的 `launchScrub`。

---

## D038 下拉圆圈只做手势反馈，刷新中只剩一条进度条

**背景**：审计发现内容网格页 `PullToRefreshBox(isRefreshing = scanning)` 与顶部 `LinearProgressIndicator` 由同一个 `scanning` 驱动，必然同屏；首屏未就绪时再叠一个居中的 `LibraryLoading` 圆圈，最多三个不确定进度同时出现。相册列表页 12-05 已把 `isRefreshing` 改成 `false` 规避，内容网格页没有跟上。另外各页的条都是普通 `Column` 子项，扫描开始/结束各让内容位移 4dp。`material3 1.5.0` 的 `PullToRefreshModifierNode.update()` 在 `isRefreshing = false` 时会跑 `animateToHidden()`（对内部 `Animatable<Float>` 做 `animateTo(0f)`，spring 无回弹），即"松手后收起"是内置的，不需要自绘。

**决定**：
1. `isRefreshing` 恒为 `false`。圆圈只承担下拉手势反馈（拖拽期是随进度旋转的箭头），松手由内置 `animateToHidden()` 收回，不再出现 spinner；刷新过程只由顶部条表达。
2. `onRefresh` 经 `rememberUpdatedState` + `remember` 固化成稳定 lambda。`PullToRefreshElement` 用 equals 比对参数、每次不等就重跑 `animateToHidden/Threshold`，滚动重组若重建 lambda 会把指示器在手指还按着时收走。
3. 五个页面（内容网格、相册列表、文件夹搜索、收藏文件夹、照片配置）统一走 `GalleryChrome.LibraryScanBar`：150ms alpha 进出、最短可见 300ms、透明时不再组合（不确定进度条带无限动画，留着空转是浪费帧）。
4. 条用页面就绪位把关（`layoutReady` / `indexReady` / `sourcesReady`），首屏只保留居中的 `LibraryLoading`，不再出现"圆圈 + 条"两套加载语义。
5. 条在 4dp 固定槽位内淡入淡出，扫描开始与结束不再位移内容。

**代价**：
- 每个库页面顶部固定多出 4dp 槽位（内容整体下移 4dp），换来零抖动。
- 圆圈不再表示"刷新中"，因此 `PullToRefreshDefaults.LoadingIndicator`（morph 版圆圈）在本项目不适用。
- 扫描短于 300ms 时，条会多留一段尾巴（最多 300ms）。

**回滚**：恢复 `isRefreshing = scanning`；各页回到自绘的 `if` + `LinearProgressIndicator`；去掉固定槽位与 `LibraryScanBar`。

---

## D039 文件夹层级改回 in-app 卡片，动效对齐 M3E 弹簧（推翻 D036 第 2/4 条）

**背景**：动效审计对照 M3E 发现三处硬伤：①进入是 `m3e_activity_enter` 的 220ms 窗口位移（`fast_out_slow_in`，即 M2 曲线），返回由系统预测卡片生成，两个方向来自两套系统，几何/时长/缓动都不成对；②窗口过渡不可 seek，进入过程中起手返回只能硬跳，违反"转场可中断、可反向"；③全仓没有 `ANIMATOR_DURATION_SCALE` 读取，无障碍"移除动画"只归零 animator scale，窗口转场仍会播 220ms。XML 调参无法解决①②——M3E 的运动是弹簧，不是时长+贝塞尔。而 `PredictiveBackDismissBox` 的 `ActivityShift` 卡片层、`sharedProgress`、`HierarchicalDismissController` 都还在，只是被 `usesCardExit() = false` 关掉了。

**决定**：
1. `LibraryMode.Tabs` 下的 `openFolder` 改为 `navigateTo(GalleryDestination.Folder(...))`，文件夹留在标签 Activity 内；widget / 通知冷启动仍走 `FolderActivity`（无父页可揭开，不需要入场）。
2. `usesCardExit()` 改为 `this is GalleryDestination.Folder`。`dismissStyle` 随之变为 `ActivityShift`，`openedForward` 让 travel 从 2 起步，工具栏箭头经 `LocalHierarchicalDismissController` 驱动同一张卡片。
3. 新增 `HierarchicalTravelSpec = spring(dampingRatio = 0.9f, stiffness = 300f)`（M3E standard 方案 slow-spatial token，约 484ms 落定），删除 `HierarchicalEnter`、`HIERARCHICAL_ENTER_MS`、`hierarchicalCommitMs`、`hierarchicalCancelMs`。进入（2→0）、提交（0→2）、取消回弹共用这一条 spec，方向互为反演而非三段手调。
4. 删除 `StandardDecelerateEasing`（`CubicBezierEasing(0,0,0,1)` 本来也不是 M3 的 `standardDecelerate`，后者是 `(0,0,0.2,1)`）；随三条时长函数一起无引用。
5. `installHierarchicalTransitions` 开头加 `animationsEnabled()` 守卫（`ValueAnimator.areAnimatorsEnabled()` 与 `ANIMATOR_DURATION_SCALE > 0` 同时成立才播），关闭时 OPEN/CLOSE 都置 `0,0`。Compose 侧不动：`spring`/`tween` 走 `MotionDurationScale`，系统开关自动归零。
6. `m3e_activity_enter/exit` 保留给搜索、编辑器、设置与冷启动文件夹；不再承担标签栈内的文件夹层级。

**代价**：
- 进入时要同时组合父网格与子网格（`movableContentOf` 双份），首帧比单 Activity 重；`Page` 的 `cellBounds` 等状态在两张网格间共享。
- 抽屉深度靠 `destinationHistory`，进程被杀后只能回到 `LibrarySession` 记录的那一页，不再有每文件夹一个 Activity 的天然栈。
- 弹簧 0.9 阻尼几乎没有回弹；M3E expressive slow token（0.8 / 200，约 600ms）会让 travel 越过 0，而 `hierarchicalPeek/Leave` 在 0 处夹紧，回弹会被吃掉，所以没选它。

**回滚**：`openFolder` 恢复 `launchHierarchical(FolderActivity.intent(...))`；`usesCardExit()` 恢复 `false`；`HierarchicalTravelSpec` 换回 `tween(280, CubicBezierEasing(0,0,0,1))` 并恢复 `hierarchicalCommitMs/CancelMs`；`GalleryBackNavTest` 的文件夹断言改回 `assertFalse`。

---

## D007 待确认事项

1. **如何合并 `main`（仍待用户明确要求）**：本分支没有 `app/`，直接合并会删除 `main` 上的 `app/`。可选：合并前从 `main` 恢复 `app/`；或只发版 `:next`、旧 `app/` 留在 `main` 历史。
2. **旧 workflow**：本分支只保留 `rewrite.yml`（D003/D009）。若需要 Fossify 上游式 release 流水线，再从 `main` 取回改造。

---

## D040 多语言收口：单一数据源 + 复数 + 系统语言入口

**背景**：首批只落了 85 条（19 个模块里的 6 个），其余 357 条在运行时静默回退中文；同时 29 条提示语硬编码在 `MediaChange`，小部件走系统语言，数量文案没有复数形态。

**决定**：

1. `tools/i18n/translations.tsv` 作为唯一数据源，一份表覆盖 508 条 key × 10 种语言；`tools/i18n/build.py` 生成全部 `strings.xml`。之前散落在 `out/` 的临时脚本不再参与构建。
2. 数量文案改为 `<plurals>`：`folders_count`、`album_prop_count`、`photo_source_count`、`action_delete_confirm_message`、`action_delete_permanent_message`、`action_delete_permanent_warning`、`security_unlock_locked`；英/俄/阿在 `build.py` 里补 `one/few/many`（阿语另含 `zero/two`），其余语言只发 `other`。
3. `MediaChangeResult.message: String?` 改为 `messageRes: Int?` + `messageCount: Int`；`MediaChange`、两个 repository 不再拼中文，统一在 `GalleryLibrary` 用 `getString(res, count)` 显示。
4. 新增 `res/xml/locales_config.xml` 与 `android:localeConfig`，把 11 种语言暴露给 Android 13+ 系统「应用语言」。
5. `FolderWidgetProvider` 取文案前先 `wrapAppLanguage`，小部件跟随 app 语言。
6. 设置项右侧箭头按 `LocalLayoutDirection` 在 `ChevronRight/ChevronLeft` 间切换（`Icons.AutoMirrored` 没有 ChevronRight）。
7. 语言选择器首项 `auto` 在运行时替换成「跟随系统」，数组仍是 `translatable="false"` 的自称。
8. 新增 `StringResourceCoverageTest`，在 JVM 上守 key 对齐、占位符、`other`。

**代价**：
- 改文案必须先改 TSV 再生成，直接改 `strings.xml` 会被覆盖。
- 繁體中文由 OpenCC `s2twp` 生成 + 术语覆盖；巴克蒂亚里语无权威词典，需母语者终审。
- 语言资源从 85 条涨到 508 条 × 9 个目录，APK 体积增量约 1 MB 以内（未压缩文本）。

**回滚**：恢复 `tools/i18n` 之前，`git checkout` 该目录与 `next/src/main/res/values*`；`MediaChangeResult` 回滚需同步 `GalleryLibrary` 的两处 `messageRes` 调用。

---

## D041 加载、进度与编辑器选择控件迁移到 Material 3 Expressive

**背景**：控件盘点（`out/Gallery-Next-M3控件清单.md`）显示主题层与菜单/底栏/按钮组已在 Expressive，但加载反馈（4 处 `CircularProgressIndicator`、1 处 `LinearProgressIndicator`）和编辑器面板选择（8 处 `FilterChip`）仍是 baseline，同一界面出现两种控件语言。

**决定**：

1. `NextTheme` 显式传 `motionScheme = MotionScheme.expressive()`。此前依赖主题默认值，行为正确但上游默认一变就会静默漂移。
2. 首屏加载、编辑器（加载与保存蒙层）、桌面小部件配置页的 `CircularProgressIndicator` 换成 `LoadingIndicator`（形状循环变形）。同尺寸，不牵动布局。
3. 扫描条**保持 `LinearProgressIndicator` 与 `4.dp` 槽位**。中途曾改用 `LinearWavyProgressIndicator` 并把槽位提到 `LinearContainerHeight`（10dp），2026-12-11 判定「波浪在进度条上读作装饰、不适合本项目」而回退；D038 的「保留高度、不位移内容」与「不可见时不组合」两条不变。
4. 扫描条淡入从 `tween(150)` 换成 `motionScheme.fastEffectsSpec<Float>()`。透明度属于 effects 弹簧，不涉及位移，因此不碰查看器手感。
5. 编辑器滤镜组与画笔模式（共 4 个 `ToggleButton`）改 `FilterChip` → `ToggleButton`，并加 `Role.RadioButton` 语义（都是单选）。裁剪比例那 4 枚 `FilterChip` **保留**：它们的 `selected` 恒为 `false`，是一次性动作（应用某个比例），`ToggleButton` 会伪造一个永不复位的选中态。
6. `LoadingIndicator` 在 material3 1.5.0 仍是实验 API，`@OptIn` 只留在 `LibraryLoading`；`MaterialExpressiveTheme`、`MotionScheme`、`ToggleButton`、`ButtonGroup*`、`FloatingToolbar*`、`ShortNavigationBar*` 经 jar 注解核对均已稳定，相应 `@OptIn` 与未使用的 import 一并删除。
7. 查看器与网格的 `tween` 逐点迁移到 motion token（无真机，按语义判断而非按时长照搬）：
   - 入场飞行（缩略图 → 全屏，2 处）→ `defaultSpatialSpec`，container transform 的档位。
   - 关闭回缩（4 处）→ 保留原「按 fling 速度选快/慢」，改为 `fastSpatialSpec` / `slowSpatialSpec` 二选一，而不是压成单条曲线。
   - 详情卡吸附（2 处）→ `fastSpatialSpec`。
   - 解码揭示与视频首帧淡入（2 处）→ `fastEffectsSpec`（纯透明度）。
   - 网格捏合回弹（1 处）→ `fastSpatialSpec`。
   - 两处布局切换 `Crossfade`（网格/列表）→ `defaultEffectsSpec`。
   - 拖动条 `scrub-strength` → `fastEffectsSpec`：该值同时驱动颜色 alpha 与 thumb 宽度，取可见的颜色为主，且 effects 的 170ms 与原 180ms 接近。
   - **保留** `animateZoom`（签名带 `durationMs`，双击缩放需要可预测时长，改弹簧会破坏 `durationMs <= 0` 的立即分支）与 `ShellMotion.HierarchicalTravelSpec`（D039）。
   - 随之删除已无引用的 `OPEN_FLIGHT_MS`、`OpenFlightEasing`、`FastDismissEasing`、`SlowDismissEasing` 与两个冗余 import。

**代价**：
- 扫描条槽位维持 4dp，不再有 6dp 的内容下移（波浪方案已回退）。
- `ToggleButton` 的默认容器色与 `FilterChip` 不完全一致（未选中为无填充 + 边框），编辑器黑底上的观感需真机确认。
- 裁剪比例组因此与相邻控件不同源，属于有意的例外，已在代码处注明原因。
- **全部动效替换均未经真机验证**。弹簧没有时长概念，原 320ms 入场、150ms 退场现在分别是 460ms、620ms 的稳定时间，查看器的跟手程度与「预测性返回」衔接需真机复核后才算完成。

**不做（2026-12-11 明确决定）**：
- 设置列表的 segmented `ListItem`：会一次性改变外观/浏览/查看/安全/数据全部设置页观感，**永久不做**。
- `MaterialShapes` 形状库与 shape-morph：**暂不做**。网格缩略图共用 `THUMB_CORNER_DP` 且 `ContentGridScreen` 的选中边框依赖同一 shape，几十个轮廓并排会成为视觉噪音。

**回滚**：控件改动（1–6）与动效改动（7）在同一次提交内，但互不依赖；回滚动效时恢复删除的四个曲线常量，并把 8 处 `motion.*Spec` 换回 `tween(...)` 即可。

---

## D042 文件夹返回方向与手势边缘解耦

**背景**：`activityMotionSign` 按 `BackEventCompat.swipeEdge` 翻转 `ActivityShift` 的横向方向：左边缘退 +X、右边缘退 −X。设置页是独立 Activity，关闭走系统预测卡片，方向不随边缘变。用户要求文件夹与设置同向，且左右一致。

**决定**：

1. 新增 `hierarchicalExitSign(layoutSign)`，只由布局方向决定：LTR +X、RTL −X，与进入方向互为反演。
2. `applyActivityShiftFrame` 去掉 `fromRightEdge` / `gestureSeek` 对横向的判断，`towardNegativeX = exitSign < 0`。
3. `fromRightEdge` 只保留给 `Card` 样式（搜索、照片配置、编辑器）；`PredictiveBackDismissBox` 的 `onGestureSeek` 与内部 `gestureSeek` 状态随之删除。
4. `ShellMotionTest` 改为断言两种边缘同号，并保留 `slideSignForLayout` 的 RTL 断言。

**代价**：右边缘手势时卡片朝右退，与手指方向相反；跟手位移只有 `width/20 − 8dp`（约 42dp），不是整屏。这是“与设置一致 + 左右一致”的必然结果。

**回滚**：恢复 `activityMotionSign` 与 `applyActivityShiftFrame` 的两个参数，测试改回镜像断言。

---

## D043 首屏加载态：contained indicator + 延迟/最短可见 + fade-through

**背景**：`LibraryLoading` 只有一个居中的裸 `LoadingIndicator`，就绪后硬切内容。0.3s 的等待里用户看到“空白 → 半个形变 → 内容啪地出现”，读起来像闪屏故障。

**决定**：

1. `LibraryLoading` 改用 `ContainedLoadingIndicator`（48dp 容器 / 38dp 图形，颜色走 `LoadingIndicatorDefaults` 的 contained token）。
2. 新增 `LibraryLoadGate(ready)`：指示器延迟 120ms 出现，最短可见 240ms；内容就绪后 `fade-through`（旧态 90ms 淡出，新内容 210ms 淡入 + 0.92→1 缩放）。120ms 内就绪则完全不显示指示器。
3. 五个库页面（相册、全部、收藏、照片、搜索）统一接入；FavoritesHome 的加载项改为包住整个 LazyColumn，避免 LazyColumn item 里再套动画容器。
4. 不新增文案：0.3s 场景不显示文字，避免新 key 扩散到 10 个语言目录。

**代价**：最坏路径（内容 300ms 就绪）总时长增加约 200ms；`AnimatedContent` 在过渡帧同时组合加载与内容；视觉未真机验证。

**回滚**：五个调用点改回 `if (!ready) LibraryLoading() else content`，`LibraryLoading` 恢复裸 `LoadingIndicator`。

---

## D044 查看器详情改 ModalBottomSheet，删除上滑手势

**背景**：`applyDismissDrag` 把 `dy<0` 转成 `sheetFraction`，详情是自绘 `Surface`（高度 0.5H），同时 pager 被上移 0.25H，观感像占满屏，也没有 M3 的 handle/scrim。用户要求删除“手指从下往上滑”的结果。

**决定**：

1. 删除上滑分支与 `sheetFraction` 的全部消费点：pager `translationY`、`userScrollEnabled` 条件、`BackHandler` 分支、sheet `Surface`、`openDetailsSheet` 的动画、`settleVerticalDrag` 的吸附。
2. fit 状态的上滑标 `movedPastSlop` 并消费，避免抬手被 `classifyZoomRelease` 判成 tap 去切 chrome。
3. 详情入口保留在底栏「详情」，改为 `ModalBottomSheet`：默认半展开、内容最高 60%、可滚动，自带 drag handle、scrim 与预测返回；加载中显示 contained indicator。
4. 删除 `PanClamp.kt` 的 `DETAILS_SHEET_*`、`collapsedSheetTopPx`、`expandedSheetTopPx`、`settleSheetTarget`、`settleDetailsSheetFraction`、`nestedScrollChain` 及 `PanClampTest` 对应用例。

**代价**：详情不再跟手上滑；`ModalBottomSheet` 引入独立 dialog window；旧常量与测试删除。

**回滚**：恢复 `PanClamp.kt` 的六个函数与测试，恢复自绘 `Surface` 与 `sheetFraction`。

---

## D045 裁切重建：直接拖动、比例模式、状态重置

**背景**：裁切只有 4 条 0–100% 滑杆，`CropOverlay` 不接手势；「自由」只是 `NormalizedCrop.Full` 重置；进入裁剪时 crop=Full，遮罩面积为 0、边框贴图片边缘，看起来和没进裁剪一样；「应用裁剪」在 220dp 折叠区以下；旋转/翻转/改尺寸后 `crop` 不重置；`cropBitmap` 在 `copy()` 失败时可能返回与源共享像素的 subset，`commit` 随后回收源图。

**决定**：

1. 新增 `CropAspect { Free, Square, FourThree, SixteenNine }` 与 `CropHandle`（4 角 + 4 边 + Move）。
2. 新增纯函数 `cropAspectRatio`、`cropForAspect`、`cropHandleAt`、`dragCrop`：自由模式改边；锁定比例时角拖锚定对角、边拖绕中心缩放；全部 clamp 在图内，最小边 = 32dp 对应像素。
3. `CropOverlay` 改为可拖动：55% 遮罩、1.5dp 白框、3×3 网格、L 形角把手、边条；进入裁剪 120ms 淡入把手。
4. `CropControls` 去掉 4 条滑杆，比例 chips 改 `ToggleButton` + `Role.RadioButton`（推翻 D041 第 5 条把比例当一次性动作的例外），并显示当前选区像素尺寸。
5. `commit`（裁剪/旋转/翻转/改尺寸）与 `undo`、`prepare` 统一重置 `crop = Full`、`cropAspect = Free`。
6. `cropBitmap` 永远返回独立 copy；`commit` 同时兜 `OutOfMemoryError`。
7. 新增 `CropDragTest`（比例、命中、自由/锁定拖动、最小尺寸）。

**代价**：没有「原图」比例（避免为一条文案扩 10 个语言目录）；旋转/翻转后选区回全图；手势精度与把手观感未真机验证。

**回滚**：恢复 4 条滑杆与旧 `CropOverlay`/`cropBitmap`，删除 `CropDragTest`。

---

## D046 全屏查看器触控热区：等分底栏、48dp 顶栏、视频条重排

**背景**：底栏四个 `ViewerAction` 的可点区域约 32×48dp（图标 24 + 两字标签 + 上下各 4），`SpaceEvenly` 留下约 64% 的死区，且死区会穿透到照片触发“隐藏工具栏”；顶栏 `IconButton` 视觉容器 40dp；视频条 4 个 `TextButton` + 播放键 + 系统播放器在 360dp 下已超宽。

**决定**：

1. 底栏改为等分动作条：四个动作各占 1/4 宽、整条 56dp 高，整条背景消费 tap，不再穿透；内容宽度上限 480dp 并居中。
2. 顶栏换 48dp 圆形 `ViewerIconButton`（按下态替代 ripple），收藏与更多之间留 4dp；日期条改为消费 tap 的 48dp 容器，点它不再隐藏工具栏。
3. 视频条：倍速改 `ToggleButton` + 横向滚动，删除底栏重复的「系统播放器」（顶栏溢出菜单已有），播放键 ≥48dp；整行不再溢出。
4. `ViewerAction` / `ViewerIconButton` 用 `MutableInteractionSource` 的按下态标出热区边界；图标 `contentDescription` 置空，由文字或按钮本身提供语义，避免 TalkBack 读两遍。

**代价**：底栏不再能“点空白隐藏”；顶栏日期区与底栏会阻挡从该区域起手的横向翻页（只吃 tap，不吃拖动）；删除键热区变宽，仍由二次确认兜底。

**回滚**：底栏恢复 `SpaceEvenly` + 旧 `ViewerAction`，顶栏恢复 `IconButton`，视频条恢复 `TextButton` 并放回系统播放器。

## D047 视频播放背景可选：跟随主题 / 深色台面 / 纯黑

**背景**：视频页一直用页面 `surface` 当 letterbox（浅色主题下是近白的 `#EFFFF7`），而封面与首帧占位又是 `Color.Black`，同一块区域在 1 秒内换三种底色；用户希望自己能决定“视频背景”，浅色主题下也要能有一个深色台面。

**决定**：

1. `ViewerPrefs` 新增 `videoBackground: VideoBackgroundMode`（`FollowTheme` 默认 / `Dark` / `Black`），存 `viewer` DataStore 的 `video_background`，未知值回落 `FollowTheme`。
2. 设置页「视频」分组首项为「视频播放背景」，走既有 `SettingsListItem` + 选择对话框（单选、摘要显示当前值），不新造控件。
3. 视频页用同一个 `videoBackdropColor()` 同时给 letterbox、封面占位、首帧 hold 上色：`FollowTheme` 取 `surface`，`Dark` 取深色主题的 `surfaceContainerLowest` / 浅色主题的 `inverseSurface`，`Black` 取纯黑。占位不再是独立颜色，打开视频不再换底色。
4. `settings-viewer.json` 增加 `videoBackground` 字段，默认 `FollowTheme`；导入时校验枚举名，非法值判为损坏。

**代价**：`FollowTheme` 下首帧占位从黑变 `surface`——这正是原先“seek 白闪”修法的反面，但现在占位与台面同色，不存在“亮矩形”可闪；选 `Black` 时顶/底栏仍是 `surface` 半透明板，浅色主题下会看到“亮栏压黑台”的对比，栏体改造留给后续条目。

**回滚**：删除 prefs 字段与设置项，视频页三处 `backdrop` 改回 `Color.Black` / 无背景。

## D048 视频台面收敛、播放条容器化、编辑器删滤镜与定高面板

**背景**：录屏逐帧取样显示，进入视频播放会经历「浅色台面 → 整页黑 367ms → 浅色」两次底色变化；黑占位是 `CoverThumbnail(drawPlaceholder = true, placeholderColor = Color.Black, fillMaxSize)` 在首帧解码窗口铺满整页造成的。同一段里，播放条是满宽直角 scrim 带、进度条要等 250ms 拿到 duration 才出现（条高跳一次），没有时间码/静音/循环；编辑器画布 `weight(1f)` + 纯黑，控制区随工具变高，切裁切/涂抹时画面纵向位移约 63dp，且默认落在滤镜面板。

**决定**：

1. 视频台面统一到 `videoBackdropColor()`（D047），封面、首帧占位、播放态共用；占位按 `videoSize` 的 `aspectRatio` 收进视频矩形，`framed` 只负责台面底色。首帧淡入仍是 `fastEffectsSpec`，cover 到 0.999 alpha 才移除，此时占位与台面同色，收尾不再有硬切。
2. 播放条改 `VideoPlaybackBar`：`Surface(28dp, surfaceContainerHigh, tonalElevation 3dp)`，内含时间码行（`videoTimecode`，`m:ss` / `h:mm:ss`）、常驻 `Slider`（无 duration 时 `enabled=false` 占位）、倍速 `ButtonGroup`、48dp 播放键、静音与循环 `IconToggleButton`。静音/循环写回 `ViewerPrefs`，与设置页同源；音量拖拽在静音时禁用，取消静音恢复原音量。
3. 编辑器删除滤镜：`EditorFilter`、`colorMatrix`、`filterBitmap`、`FilterRow`、VM 的 `filter` 字段与分支、`edit_filter_*`/`edit_tool_filter` 文案、相关单测一并移除；默认工具与外部 CROP 入口都落到 `EditorTool.Crop`，`startInCrop` 参数从 `EditorActivity` → `ImageEditorScreen` → VM 全链删除。
4. 编辑器控制面板定高 184dp（48/48/48/40 栅格，两种工具共用），画布用 `weight(1f)` + `surfaceContainerLowest`；尺寸输入改 40dp 圆角 `SizeField`，比例与画笔模式都用 `ButtonGroup`，色板 40dp 触摸/32dp 视觉，文字动作同基线。
5. 保存区改「撤销 IconButton + 主按钮 + 溢出菜单」：主按钮是「另存到同目录」（外部 output 时是「保存」），菜单保留覆盖原图/另存到同目录/另存到其他位置/保存到指定位置。
6. 查看器栏体：顶/底栏改为 8dp 内缩、28dp 圆角的浮动 `Surface`，各自带 96/160dp 的 scrim 渐变；`chromeVisible` 从硬切 alpha 改为 `fastEffectsSpec` 淡入淡出；顶栏日期用 `Crossfade(180ms)`；视频的「编辑」动作 `enabled=false`（不再落到「无法编辑视频」页）。

**代价**：播放条比旧 scrim 带高（约 156dp），小屏横屏时会遮住更多画面；`Slider` 常驻后无 duration 时是一根禁用轨道；滤镜是功能删减，`settings-viewer.json` 之外的旧编辑历史不含滤镜；编辑器面板在极矮窗口里不再滚动，而是压缩画布。

**回滚**：恢复 `EditorFilter` 与三处滤镜代码/文案/测试，面板改回 `heightIn(max = 220.dp).verticalScroll`，播放条退回 `Column + scrim` 并删掉静音/循环/时间码。

## D049 「视频播放背景」扩展为「媒体浏览背景」

**背景**：D047 的台面只作用于视频。图片查看器和视频共用同一个 `ViewerScreen` 与同一块页面底色，翻页从照片滑到视频时底色会在 `surface` 与用户选的台面之间切换；设置项叫“视频播放背景”也解释不了“图片为什么不变”。同时它存在 `viewer` DataStore 里，和“外观偏好”的归属不一致。

**决定**：

1. 枚举改为 `MediaBackgroundMode`（`FollowTheme` / `Dark` / `Black`），解析、`backdropIsDark` 与一次性迁移函数移到 `userdata/MediaBackground.kt`；`ui/MediaBackdrop.kt` 负责把模式映射成 `(color, isDark, chromeScheme)`。
2. 适用范围限定为**全屏媒体浏览**：图片与视频共用台面；页面根 `Box` 改画 `mediaBackdrop.color`，`VideoPage` 的 letterbox/封面占位沿用同一颜色。
3. 台面为深色而主题为浅色时，chrome 用**同配色的深色方案**（`rememberAppColorScheme(true)`，从 `NextTheme` 抽出）：顶栏、底栏、播放条都包在这套 scheme 里，图标/文字/滑块自动反相；scrim 渐变在深色台面下从 0.22/0.25 提到 0.42/0.5。
4. 状态栏与导航栏图标由查看器按 `backdrop.isDark` 覆盖，退出时恢复为主题值——否则浅色主题 + 黑台面会出现黑底黑图标。
5. 存储迁到 `AppSettingsFile.mediaBackground`（`""` 表示未选择）。首次启动由 `GalleryRuntime` 把旧的 `viewer/video_background` 采纳一次；用户之后显式选“跟随主题”不会再次迁移。`ViewerPrefs.videoBackground` 降级为只读迁移源。
6. 设置项改名为「媒体浏览背景」，从“查看 → 视频”移到“外观与主题 → 显示”，并加一行说明：深色背景只用于全屏查看，相册与列表仍跟随主题。
7. 备份：`settings-appearance.json` 增 `mediaBackground`（校验枚举），`settings-viewer.json` 去掉该字段（旧文件靠 `ignoreUnknownKeys` 继续可读）。
8. 相册网格/搜索/首页本轮**不接入**：它们不是“换底色”而是“整页深色主题”，需要嵌套 scheme、占位色、空态与转场三层一起改，属于独立的第二阶段；先保持主题色，避免文字与 `surface` 同色的对比度事故。

**代价**：设置项名字比实际作用范围宽（用说明文案兜住）；浅色主题 + 纯黑查看器时，`inverseSurface` 生成的深色 chrome 与纯黑台面有一档明度差；`video_background` 旧键仍在磁盘上留值。

**回滚**：删除 `mediaBackground` 字段与设置项，`ViewerScreen` 改回只给视频上色并删掉 `rememberMediaBackdrop`/系统栏覆盖，恢复 `settings-viewer.json` 的 `videoBackground`。

## D050 冷启动不阻塞主线程、扫描合并、返回栈两道门闩

**背景**：Actions 构建产物的实机测试反馈三处 P0。① 冷启动偶发停在加载态，划掉后台重开正常；② 从查看器或文件夹快连两次返回直接回到桌面；③ 底栏搜索 → 打开文件夹 → 返回落到 tab 首页而不是搜索结果。排查结论：冷启动是「首帧前的主线程串行读盘 + 首扫被 1 s 去抖的 ContentObserver 反复取消 + 加载门没有超时出口」三者叠加；两次返回是「查看器关闭飞行期间与卡片退出动画期间，全窗口没有任何 enabled 的返回回调」，`onBackPressed()` 于是走 fallback `finish()`；搜索是 `openFolder` 对 Search 模式显式 `activity.finish()`，把搜索窗口和查询串一起销毁。

**决定**：

1. `NextActivity` 不再用 `runBlocking` 读 `album_home` DataStore。`startupDestination` 改为可空：恢复态直接用 `LibrarySession`，冷启动第一帧只画 `windowBackground`，下一帧用首个 prefs emission 解析起始目的地后组出 `GalleryLibrary`。
2. `DefaultMediaRepository.refresh()` 不再取消正在跑的扫描，改为单 worker + `scanRequested` 合并：跑完当前 pass 后按最新 generation 再跑一次；`workerToken` 保证被补丁取代的 worker 不会清掉新 worker 的 `scanning` 标志；扫描异常不再逃逸出协程（原先会带走整个进程），保留上一份快照等下次刷新生效。`publishPatched` 仍是唯一需要取消在跑扫描的地方。
3. `GalleryRuntime.refresh()` 每个进程只 hydrate 一次缓存；`hydrate` 只填空状态，不覆盖已发布的快照。
4. `LibraryLoadGate` 增加 `slowAfterMs` 与 `onRetry`：等待超过 8 s 后把 spinner 换成「媒体库读取得有点慢 + 重试」，相册首页接 `onRefresh`。等待期不再是一个没有任何出口的不确定进度。
5. 返回门闩两处。`ViewerScreen` 的 `BackHandler` 全程 enabled：关闭飞行期间到达的返回记为 `onBackWhileClosing()`，宿主用 `popAfterViewerBack` 在 `session == null` 之后补一层（tabs 走 `navigateUpFromDestination`，独立窗口走 `performSystemBack`）。`PredictiveBackDismissBox` 在 `dismissing` 期间注册空 `BackHandler`，把卡片退出动画里的第二次返回吞掉。
6. 搜索：`openFolder` 不再对 `LibraryMode.Search` 调 `activity.finish()`，文件夹窗口压在搜索窗口之上，关闭即回到搜索结果；`searchQuery` 改 `rememberSaveable`，旋转/进程重建后关键词仍在。
7. debug 构建启用 `StrictMode`（`system/DebugStrictMode.kt`，只 `penaltyLog`），以后主线程读写盘会在 logcat 里被点出来。

**代价**：
- 冷启动第一帧只画窗口底色，起始目的地比原先晚一帧决定（默认顺序已解锁的用户会看到一次极短的底色帧）。
- 扫描合并意味着大库扫描期间的新改动要等当前 pass 结束才进快照（最多一个 pass 的时长），换来的是永不饥饿。
- 卡片退出飞行期间被吞掉的那次返回不会补发，用户需要再按一次；刻意取舍为「宁可少退一层，也不回桌面」。
- 慢速态只在相册首页启用：搜索页、收藏、照片配置仍是纯 spinner（它们的 `ready` 不是首扫，暂不加超时）。

**回滚**：`NextActivity` 恢复 `runBlocking` 与不可空 `startupDestination`；`DefaultMediaRepository` 恢复 cancel-then-relaunch 与 `myGen == currentGeneration` 复位；`GalleryRuntime` 每次 refresh 都 hydrate；删掉 `LibraryLoadGate` 的两个新参数、`LibraryLoadSlow`、`DebugStrictMode.kt`；`ViewerScreen` 改回 `BackHandler(enabled = !closing)` 并删 `onBackWhileClosing`/`popAfterViewerBack`，`PredictiveBackDismissBox` 删掉吞返回；`openFolder` 加回 `if (mode is LibraryMode.Search) activity.finish()`，`searchQuery` 改回 `remember`。

## D051 媒体浏览栏体改 docked：满宽、无圆角、栏体吃 letterbox

**背景**：D048 §6 把查看器的顶/底栏做成了 8dp 内缩、28dp 圆角的半透明浮动胶囊，视频播放条再叠一条胶囊并抬高 80dp。实机截图里这会读成"两条浮在画面上的板"，既不属于图片也不属于页面；同时栏体压在内容上，必须靠上下 scrim 渐变把文字和图片分开。用户要求改成非悬浮样式，并明确：栏体要吃 letterbox，不遮任何像素，因此不再需要 scrim；视频条并入同一条带，删掉 80dp 抬升。

**决定**：

1. 采用 M3 Expressive 的 **docked** 形态（官方定位是 BottomAppBar 的替代）：满宽、无圆角、无阴影，内容带 64dp，系统 inset 在内容带**之外**但在表面**之内**（`statusBarsPadding()`/`navigationBarsPadding()` 放在 `background` 之后、`height` 之前），内侧用 1dp `outlineVariant` 发丝线代替阴影。颜色用 `surfaceContainer` + `onSurface`，深色台面时仍走 `chromeScheme`（D049）。
2. 媒体视口 = 窗口减去两条栏。`HorizontalPager` 用 `padding(top = topInset, bottom = bottomInset)` 收进两条栏之间，`fitNow`／开合飞行／`landingCell`／dismiss 范围全部改用这个视口（`gestureViewport` 扩到 6 个槽，第 6 个存顶部偏移）。页面拿到的 `contentTopPx` 只用于把 viewer 空间的 `flightRect` 平移进页面空间（新增纯函数 `ViewerRect.offsetBy`）。
3. 关闭飞行期间 inset 冻结（`chromeShown = chromeVisible || closing`），否则关闭动画会在移动的视口里重新测量，照片会被拖着走。视频页额外把 `transportInset` 冻结，避免关闭瞬间视频变大。（D080 起 inset 与栏体可见性无关，这条已被取代。）
4. `VideoPlaybackBar` 去掉 `Surface(28dp)`、`tonalElevation` 与 80dp 抬升，改成 `surfaceContainer` 的三行带（时钟/静音/循环 40dp、Slider 36dp、倍速 + 播放 48dp，共 124dp），贴在视频页底部；视频页把这块高度让出来（`padding(bottom = transportInset)`），于是"媒体 / 播放带 / 动作带"三段齐平，视觉上是一条 docked 底栏。看图时视频页滑走，播放带随之离开，不会在照片页留空。
5. 删掉上下两条 scrim 渐变：栏体不再压画面，渐变没有存在意义。

**代价**：
- 媒体可用高度少了约 64dp×2 + 状态/导航 inset；竖屏 20:9 上看 16:9 视频仍有充足画面，但极端小屏（含大字号）会更紧。
- 隐藏 chrome 时 inset 动画会重排 pager：照片走 180ms 补间；视频改成 snap，避免 SurfaceView 每帧改尺寸。视频"变大"会读成一次跳跃而不是平滑放大。
- 视频播放带现在属于视频页，翻页时会跟着滑走；旧实现是常驻 viewer 的浮层。
- `fitNow` 按"动作带"计算，视频页内部再让出播放带，因此视频的开合飞行终点比真实视频矩形略大（约 124dp 的拟合差），只在飞行途中可见。

**回滚**：把顶/底栏改回 `Row` + `background(chromeSurface, RoundedCornerShape(28.dp))` + 8dp 内缩，恢复两条 scrim 渐变与 `VideoPlaybackBar` 的 `Surface` 胶囊及 80dp 抬升；删除 `topInset`/`bottomInset`/`mediaTopPx`/`contentTopPx`/`transportInset` 与 `ViewerRect.offsetBy`，`gestureViewport` 回 5 槽。

## D052 屏幕方向选项：补全内容色 + 选中态加对勾 + 调色板对比度测试

**背景**：截图取样显示选中项是 `#F0EFD2 on #FFDEAB`，对比度 **1.15:1**（AA 正文要求 4.5:1）。原因是四个 `ToggleButton` 只覆盖了 `containerColor`/`checkedContainerColor`，`contentColor`/`checkedContentColor` 走库默认，落到与容器同明度的角色上。调色板本身没问题：`mint_jelly` 的 `onSecondaryContainer=#664E23` 落在 `#FFDEAB` 上有 **6.08:1**。

**决定**：

1. 四个按钮共用一份 `ToggleButtonDefaults.colors(...)`，四个颜色全部显式给出：`surfaceContainerHighest` + `onSurface` / `secondaryContainer` + `onSecondaryContainer`。
2. 选中项同时画 16dp 对勾（`labelLarge` 前 6dp 间距），选中状态不再只靠颜色区分；文案 `maxLines=1` + 省略号，避免加图标后换行。
3. 「固定方向」展开的三行单选显式给文字色：选中 `onSecondaryContainer`、未选中 `onSurface`。
4. 新增 `ThemeContrastTest`：对 20 个预设 × 6 种调色板 × 明暗共 240 套 scheme，断言 `onSurface/surface`、`onSurface/surfaceContainerHighest`、`onSurfaceVariant/surfaceContainerHighest`、`onSecondaryContainer/secondaryContainer` 均 ≥4.5:1，并附 WCAG 相对亮度实现与对称性断言。

**代价**：对勾让选中项宽度增加约 22dp，极窄屏（<320dp）文案可能省略；240 套 scheme 的生成会让该测试比其它纯函数测试慢几百毫秒。

**回滚**：删掉 `optionColors` 里的两个 content 参数与 `OptionLabel` 的对勾，删 `ThemeContrastTest`。

## D053 图片编辑器舞台固定深色

**背景**：舞台是 `surfaceContainerLowest`（浅色主题即纯白），裁切遮罩按整块画布扣掉裁切框画 55% 黑：取样显示涂抹模式 letterbox 为 `#FFFFFF`、裁切模式同一区域为 `#737373`，同一张图在两个工具间切换就换了一次底色。用户选择"舞台保持深色背景"。

**决定**：

1. 舞台改为固定深中性色 `EditorStageColor = #16181C`（不跟随主题）：55% 黑遮罩落在它上面几乎是同色，于是"压暗"只作用于图片本身，两个工具、明暗主题下背景完全一致。
2. 舞台上的文字（载入失败提示）改用 `EditorStageContent`（90% 白），不再用 `onSurface`。
3. 遮罩仍按整块画布绘制（不再需要裁到图片矩形）：在深色舞台上它只对图片可见，改动面最小。

**代价**：浅色页面里出现一块深色舞台，与周围 `surface` 有明显明度差；这是刻意的"暗房"语言，也顺带让白色画框、网格、角标更清楚。舞台不再随主题变化，属于绕过主题的固定色，需在新增绘制时沿用同一常量。

**回滚**：`.background(EditorStageColor)` 改回 `MaterialTheme.colorScheme.surfaceContainerLowest`，错误文案颜色改回 `onSurface`，删除两个常量。

## D054 画笔自定义颜色：HSV 色轮 + HEX 输入

**背景**：画笔只有 7 个固定色，没有自定义入口，`brushColor` 只活在 ViewModel 里；用户要求美化并支持调色盘与手动 HEX。

**决定**：

1. 纯函数先行（`editor/BrushColors.kt`）：`hsvToArgb`、`argbToHsv`、`parseBrushHex`（接受 `#RGB`/`#RRGGBB`/无 `#`）、`formatBrushHex`、`brushContentOn`；配 `BrushColorsTest`（主色/极值/往返/非法输入/最近色去重与容量）。
2. HSV 作为选择器自己的状态，而不是每帧从 ARGB 反推：黑与白会把色相塌回 0，拇指会在手指底下跳。
3. 色板行改 6 个精选色 + 1 个自定义入口（7×40dp + 6dp 间距 = 316dp，360dp 屏单行放得下，不需要滚动，入口不会被藏起来）。选中态 = 2dp `primary` 环 + 按底色亮度取黑/白的 16dp 对勾。
4. 自定义入口打开 `ModalBottomSheet`：200dp HSV 色轮（色相=角度、饱和度=半径、亮度作压暗层）、亮度 `Slider`、HEX 输入框（过滤非法字符、非法时 `error` 文案）、最近使用 5 色、"取消/使用该颜色"。
5. 最近色存进程内（`BrushPaletteMemory`）：跨进程持久化要给 settings 契约和备份加字段，属于产品决定，本轮不做。
6. 文案 7 条只加到 `tools/i18n/translations.tsv` 再跑 `build.py`（518 key × 10 语言）。

**代价**：色板去掉紫色（改为进入取色器自选）；最近色重启进程后清空；色轮是自绘 Canvas，没有系统组件的无障碍语义（HEX 输入是同功能替代路径）。

**回滚**：`DrawControls` 恢复 7 个固定色与内联描边逻辑，删除 `BrushColorSheet.kt`、`BrushColors.kt`、`BrushColorsTest.kt` 与 7 条文案。

## D055 裁切面板四行栅格、尺寸进 sheet、裁切框收敛

**背景**：裁切面板把 5 组控件塞进 184dp：比例组、两个 40dp 尺寸输入框、"2040 × 725 / 应用尺寸"、以及一行 4 个 `TextButton` 还带 `horizontalScroll`。"应用裁剪" 与"旋转/翻转"同级同形，主次不分；横向滚动在窄屏和横屏下会溢出；裁切框同时画 1.5dp 白框、3dp 角标、四边中点短棒和常显三分网格，信息过载。

**决定**：

1. 面板回到与涂抹共用的 48/48/48/40 栅格（总高仍是 184dp，切工具不改画布尺寸）：
   - 48：比例 `ButtonGroup`（自由/1:1/4:3/16:9）不变；
   - 48：裁切输出摘要 `宽 × 高 px` + `TextButton("调整尺寸")`；
   - 48：`TextButton("重置裁切框")` + 右侧旋转/水平翻转/垂直翻转，去掉 `horizontalScroll`；
   - 40：`FilledTonalButton("应用裁剪")` 满宽，成为唯一的主操作。
2. 尺寸输入移入 `ModalBottomSheet`：两个 `OutlinedTextField`（数字键盘）、"锁定比例" `Switch`（按当前位图比例镜像另一侧）、取消/应用。两个字符串仍由屏幕持有并随 `model.base` 重置，所以取消不会留下脏值；校验失败时 toast 并**保持 sheet 打开**（`onResize: () -> Boolean`）。
3. 新增"重置裁切框"：`crop = Full` + `aspect = Free`。
4. 裁切框：外框降到 1dp、白 92%；角标臂长 18→14dp、粗细 3→2.5dp；删掉四边中点短棒（整条边本来就能拖，`CropHandle` 覆盖八个方向），改为拖动时在被拖的那条边上画 3dp 高亮；三分网格只在按住手柄时以 0.3 alpha 淡入（120ms），松手淡出。
5. 工具切换用 `AnimatedContent`（`defaultEffectsSpec` 淡入 + `defaultSpatialSpec` 0.97 起）代替硬切；高度固定，画布不动。

**代价**：改尺寸多了一次点击；静止状态看不到三分线（对齐参考变弱，但拖动时立刻出现）；摘要（裁切输出尺寸）与 sheet（整图尺寸）是两个概念，放在同一行需要靠"调整尺寸"的措辞区分。

**回滚**：恢复 5 行面板与 `SizeField`/`horizontalScroll`，`onResize` 改回 `() -> Unit`；`CropOverlay` 画回四边中点短棒与常显网格（alpha 0.35）；去掉 `AnimatedContent`、`ResizeSheet` 与"重置"按钮及 4 条文案。

## D056 选择顶栏：固定五项，复制/移动/分享移入分组面板

**背景**：选择态顶栏直接复用浏览工具条的快捷动作，默认值是 分享/删除/复制到/移动到/收藏，于是顶栏出现 5 个无文字图标，删除紧挨复制；溢出菜单把 17 个动作平铺在一个下拉里，没有分组。

**决定**：

1. 顶栏固定为「退出 / 已选 N 项（+类型与体积摘要）/ 收藏 / 更多 / 删除」，与 `ContentShortcuts` 解耦；浏览顶栏仍然读用户配置的快捷方式。
2. 复制到、移动到、分享进入「更多」面板的「转移」分组；面板按 选择 / 转移 / 编辑 / 信息 / 危险 分组，不可用项**不显示**并在底部说明「含视频，已隐藏 N 个仅图片可用的操作」。
3. 动作可用性抽成纯函数 `selectionActionsFor(SelectionActionContext)`：视频在选中集合里时旋转/改尺寸/修正拍摄时间消失；重命名、设为、打印、快捷方式只在单选时出现；回收站只给恢复与删除。
4. 相册页复用同一顶栏与面板，动作集为 复制到/移动到/收藏/隐藏/删除。
5. 顶栏切换同步引入 `SelectionState(scope, ids, anchor)`（`browse/SelectionModel.kt`），选择从「一组路径」升级为「带作用域与锚点的模型」，为 D057 的连续选择铺路。

**代价**：复制到、移动到、分享各自多一次点击；摘要行在 1.3 倍字号下最多显示一行（截断而不换行）。

**回滚**：`SelectionTopBar` 换回原来的 `TopAppBar` + `toolbarShortcuts.forEach`，面板换回 `ExpressiveDropdownMenu`。

## D057 选择器改全屏 Activity，文件夹与文件均可多选

**背景**：复制到/移动到只有一个空文本框，label 是「目标文件夹路径」，用户必须从零手打绝对路径；后端 `ensureParentDirectories` 直接 `mkdirs`，打错一个字母就在磁盘上静默建出一串新目录，文件落进去后在应用里再也看不到。相册的复制/移动是另一套同样的输入框。仓库里没有任何 SAF 实现（`grep ACTION_OPEN_DOCUMENT_TREE` 为空），所以「完整文件浏览」只能靠 `File.listFiles`（需 AllFiles）或索引快照。

**决定**：

1. 新增 `FolderPickerActivity`（全屏窗口，不是 `ModalBottomSheet`）：sheet 的拖拽手柄会和列表滚动抢手势，而且返回栈要单独协调；独立 Activity 与现有搜索/文件夹/编辑窗口一致，「返回 = 上一层目录」自然成立。
2. 选择器内部拆成三个互不引用的状态：`cursor`（浏览位置）、`chosenFolders`、`chosenFiles`。混成一个路径变量会让「浏览 A 但已勾 B 和 C」无法表达。
3. 行交互分权：点整行 = 勾选，点行尾 `›` = 进入目录。
4. 允许同层多个文件夹，**禁止父子混选**（`relatedFolders`）：含父含子的目标集合没有正确复制语义，同一批文件会被写两遍。
5. 底部动作条常驻「新建文件夹」；新建即进入并自动勾选。`createFolder` 是全项目唯一创建目录的地方，并做名称校验（非法字符、`..`、同名）。
6. 路径条保留「输入路径」作为高级逃生口，但必须走 `validateDestination`：不存在只报错，绝不创建。
7. 后端硬化：`copyItems` / `moveItems` / `copyFolder` / `moveFolder` 在目标不存在时返回 `error_dest_missing`，不再 `mkdirs`；目标是自身后代时返回 `error_dest_descendant`。`ensureParentDirectories` 只服务回收站内部的移动。
8. 相册的复制/移动改用同一个选择器；网格与相册列表里原来的目标路径对话框被删除。
9. 连续选择：长按（系统长按超时）后拖动即刷选，靠上下边缘 56dp 时自动滚动（2–14dp/帧）。落在未选中的项上是追加，落在已选中的项上是取消；区间每一步都从手势开始时的集合重算，因此往回拖会缩小而不是累加。松手后锚点移到最后一个经过项，再次长按拖动继续追加。手势期间位移全部 `consume()`，否则列表会滚动把区间带跑。

**代价**：拖选手势与捏合缩放、右缘刷条共用同一层 pointer，边缘滚动和快速反向拖需要在真机上再调；选择器在只有普通媒体权限时不列磁盘文件，只提示去授予所有文件访问。

**回滚**：删除 `FolderPickerActivity`、`PickerState.kt`、`PickerContract.kt`、`SelectionDragModifier.kt`，四个入口改回 `MediaChange.Copy(paths, dest)` 并恢复对话框；后端四个函数的 `isDirectory` 判断与 `isDescendantPath` 判断可单独保留（它们是纯修复）。

## D058 同名冲突：每次操作询问一次，覆盖不进回收站

**背景**：冲突策略原先是 `uniqueDestination` 静默改名，用户不知道目标目录里多出一批 `(1)` 文件。要求「每次检测到冲突都弹窗让用户明确选择重命名/跳过/覆盖」。

**决定**：

1. 「每次」按**每次操作**实现，不是每个文件：一次预检列出冲突数量，弹一次 `ConflictSheet`（重命名 / 跳过 / 覆盖 + 「应用于本次全部 N 项」默认勾选）。批量移动 40 张、冲突 12 个只问一次；用户取消「应用于全部」才逐项询问。
2. `ConflictPolicy` 三态进 `MediaChange.Copy/Move` 的可选字段；为空时执行器一律按 `Rename` 处理，保证老路径行为不变。
3. **覆盖直接替换目标文件，不进回收站**（用户明确不需要「一律移入回收站」）。界面必须在选择「覆盖」时用错误色写明不可撤销，这是不可逆操作唯一可接受的呈现方式。
4. `Skip` 不计为失败：结果里 `skippedCount` 单独记，提示「N 项已跳过」；失败项与跳过项分开统计。
5. 相册整目录的复制/移动仍走 `Rename` 冲突策略（不做覆盖），因为目录级覆盖的语义无法向用户解释清楚。

**代价**：覆盖不可撤销，误操作只能靠再次复制回来；预检只读目标目录的直接子项，嵌套目录里的同名文件不在本次询问范围内。

**回滚**：`MediaChange.Copy/Move` 去掉 `conflicts` 字段，`ConflictSheet` 与 `collisionNames` 删除，`MediaChangeResult.skippedCount/renamedCount` 保留无害。

## D059 界面放大：三档字号与随档增长的行高

**背景**：`sp` 跟着系统字号放大而 `dp` 不跟，所有「文字 + 固定高度」的组件在 1.3 倍字号开始裁字（查看器底栏标签变成「详…」），1.5 倍以上堆叠布局直接挤爆。选择器行高写死 56dp，副标题只能截断。

**决定**：

1. 新增 `ui/FontTier.kt`：`fontScale < 1.3 → Compact`、`< 1.5 → Comfortable`、`≥ 1.5 → Large`，全应用只认这一个判断，禁止各页面自己比较字号。
2. 行高按档位增长而不是乘系数：查看器底栏 64/72/80dp（Large 时标签允许两行），编辑器控制行 48/52/56dp（面板 = 4 行，切工具仍不改画布尺寸），选择器行 56/64/72dp。
3. `Large` 档下 `FontTier.stacksText` 为真，编辑器的 64dp 左标签列改为「标签在控件上方」的堆叠布局。
4. 手势阈值（长按、8dp、24dp、边缘 56dp）**不随字号变化**：手势是肌肉记忆，不该因为字体变大而改变判定。
5. 溢出时的降级顺序固定为「缩文字 → 换行 → 移入更多 → 隐藏」，主操作永不隐藏。

**代价**：Large 档下画布与列表可视行数明显减少，这是放大字号的必然代价；查看器底栏在 320dp 宽设备 + 2.0 倍字号下第 4 个动作可能仍需截断一次。

**回滚**：`viewerBarHeight` / `editorRowHeight` / `pickerRowHeightFor` 三处调用改回固定 64/48/56dp，删除 `FontTier.kt` 与三个测试分支。

## D060 相册长按改为多选后的入口迁移

**背景**：D056 把相册列表的长按从「打开单个相册菜单」改成了「进入多选」（这是做拖动连续选择的前提）。改完之后，原菜单里那些**单个相册**才成立的操作用户再也找不到：置顶、自定义排序上移/下移、排除、删除空文件夹、属性、新建相册。

**决定**：

1. 选中**恰好一个**相册时，动作面板末尾追加一个独立分组「单个相册的操作」，点开就是原来的相册菜单（置顶 / 上移 / 下移 / 排除 / 属性 / 删除空文件夹 / 删除）。多选时该分组不出现，因为这些操作没有多选的语义。
2. 新建文件夹放进相册页顶栏的溢出菜单：打开选择器，用户可以现场创建目录。这是全项目第二个创建目录的入口，走的仍是 `createFolder` 的同一条校验路径。
3. 相册的删除改为多选批量：选中的目录统一走 `DeleteFoldersToRecycle`，并带一次确认；原来单个删除的确认对话框保留在菜单路径里。
4. 分组头（日期标题）的整组选择改为整组上报一次（`groupSelectionTarget` 纯函数），不再逐项 `onToggleSelect`：旧实现每项都读同一个 `selecting` 快照并按 `List` 顺序重建集合，大分组下既有丢项风险又是 O(n) 次重组。

**代价**：单相册菜单多两次点击（长按 → 选中 → 更多 → 单个相册的操作）；「排除」这类低频危险操作藏得更深，属于有意的防误触。

**回滚**：`FolderListHome` 恢复 `onLongClick = { menuAlbum = album }`，删除面板里的单相册分组与顶栏溢出入口。

## D061 选择动作收进一个右上角菜单，拖动多选修到能用

**背景**：D056/D057/D060 那一版在真机上有三处结构性问题。`more` 打开的是整屏 `ModalBottomSheet`，用户点角落的三点却从底部升起一块新表面；相册多选里「单个相册的操作」还要再点一次、再开一个 `AlertDialog`，等于一个菜单里套一个菜单。更严重的是拖动多选：`pointerInput(enabled)` 的键不含回调，手势协程拿到的是**首次组合**的闭包（那时的 selection 是空的），而每次画一格都会重组并重建 modifier，节点一 reset，正在进行的拖动被取消——表现就是「长按选中一个，之后怎么拖都没反应」。

**决定**：

1. 选择顶栏动作顺序固定为「收藏 / 删除 / 更多」：收藏可逆、放最左；删除带确认、放中间；更多在最右，因为它从那弹出、向右下展开。
2. `more` 改回 Material 3 Expressive 的锚定菜单（`DropdownMenuPopup` + `DropdownMenuGroup`），不再用 `ModalBottomSheet`。页面留在背后，视觉上就是「从按钮上掉下来」。
3. 菜单只有一层。媒体选择的动作按 传输 / 编辑 / 信息 / 危险 分成形状分组，收藏与删除从菜单里去掉（顶栏已经有了），仅回收站保留「永久删除」行。相册选择把置顶 / 上移 / 下移 / 隐藏 / 排除 / 属性 / 删除空文件夹直接放进第一个分组，删掉 `ALBUM_MENU_ACTION` 与那个二级 `AlertDialog`。
4. 菜单内容自带滚动并限高 `0.62 × 屏幕高`：`DropdownMenuPopup` 不接受 `ScrollState`，行数一多就会被弹窗高度裁掉且无法滚动，所以由调用方保证能看到最后一行。
5. `selectionDrag` 用 `rememberUpdatedState` + `remember` 固定 modifier 实例，回调永远读到最新组合；指针事件改在 `PointerEventPass.Initial` 取，消费发生在网格之前，才真正阻止列表跟着滚。手势开始时用**按下**时的选择快照决定加/减（长按可能已经被单元格自己抢先选中一格），并在边缘自动滚动时持续补画。
6. `applySelectionPaint` 在宿主里读当前 `selection` 再合并，不再用首次组合捕获的 `selectedIds`。
7. 「改尺寸」弹窗改为宽 + 高两个输入框 + 锁定比例。原实现只有一个「最大边长」，却被当成 `size × size` 传给每张图；现在用首个可读图片的像素尺寸（含 EXIF 四分之一转）预填，超过 1920 的按长边缩到 1920，编辑器仍按各自的宽高比缩进这个框、不放大。
8. 查看器底栏与顶栏图标的点击态换成真正的 `ripple(color = tint)`：原来的 8% 纯色底在深色衬底上看不见。

**代价**：菜单最长的一屏（单图 12 行）需要滚动才能看到最后一组；相册的「单个相册的操作」与多选动作在同一屏里，没有再分一次层。`folderDest*` 那套「手输绝对路径」的相册复制/移动对话框自此没有入口（相册复制/移动走选择器），本次不删，留作单独清理。

**回滚**：`SelectionTopBar` 的 `menu` 槽改回 `onMore` + `SelectionActionSheet`；`SelectionDragModifier` 恢复 `pointerInput(enabled)` 与 Main 透传；`ResizeDialog` 换回单字段；`ViewerAction`/`ViewerIconButton` 恢复 `indication = null` 加手绘 8% 底。

## D061 选择动作收进一个锚定菜单

**背景**：D056 把选择动作放进底部 sheet，实际使用后发现两件事：底部 sheet 会盖住正在看的内容（选择态下用户往往还要确认自己选了什么），而且一个 sheet 加一个顶栏等于两次容器切换。菜单三分组后仍然显得「像设置卡片」。

**决定**：

1. 全部选择动作进**一个**从 `⋮` 锚定展开的菜单，不再开第二个容器（无子菜单、无底部 sheet）。
2. 顶栏顺序改为「收藏 ｜ 删除 ｜ 更多」：删除从角落挪到中间，`⋮` 占据角落（菜单向下展开的位置最自然，也离误触最远）。
3. 分组只是菜单内的形状分隔，不做标题行——保留在 `SelectionMenuSection.title` 里供无障碍使用。

**代价**：菜单高度有上限（`DropdownMenuPopup` 不会自己滚动），所以菜单内容自带 `verticalScroll` 与 62% 屏高上限；超长选择（图片 + 视频混合）时部分动作要滚动才能看到。

## D062 菜单分组改成连续列表 + 簇内标题

**背景**：D061 之后的菜单把每个分组画成独立的圆角簇，标题悬在两簇之间（截图可见「转移」浮在上一簇下方、没有归属），整体读起来像四张叠起来的设置卡片，与图片应用的轻量动作表不符。

**决定**：

1. 一个连续列表：顶部是选择摘要（复用顶栏的「已选 N 项 / N 张图片 · N 个视频」），下面用 1dp `outlineVariant` 发丝线分隔分组，不再用簇间实体间距制造卡片感。
2. 分组标题进入分组内部（簇内首行），`labelMedium` + `onSurfaceVariant`；「危险操作」额外加 12dp 间距并使用 `error` 色标题——这是唯一靠惯性不该到达的位置。
3. `⋮` 改成 `secondaryContainer` 圆底的 tonal 按钮：它是全部动作的唯一入口，不能和收藏、删除两个普通图标同权。
4. 新增 `TonalToolIconButton`（`GalleryChrome.kt`）供其他「一个图标背后是一组动作」的入口复用。

**代价**：菜单变高（多了摘要行与标题行），在 5.5 寸屏 + 1.5 倍字号下打开即需滚动约半屏；这是把「可读」换「紧凑」的有意取舍。

## D063 编辑器说明行删除；刷选高亮改为逐格

**背景**：编辑页标题下的 `编辑页说明`（「保存时会写回打开时的拍摄信息，像素已按当时的方向摆正。」）是不可操作的承诺，占一行且每次进编辑器都占画布；同时刷选时覆盖整段的单一大矩形，在选中区恰好是矩形时读作「多出一圈框」，L 形路径还会框住没经过的格子。

**决定**：

1. 删除说明行。承诺改为**保存成功时**说一次（`已保存，拍摄信息已保留`），并保留一个 `ⓘ` 入口用 `ModalBottomSheet` 显示原文；标题从 `headlineSmall` 降到 `titleLarge`，与 48dp 行高对齐。
2. 刷选高亮改为**逐格**标记：每格内 10% 填充 + 1.5dp 边框，不跨格；`visible` 由手指状态驱动，抬指后 140ms 淡出而不是瞬间消失。
3. 删除旧的 `paintedRect`（外接矩形）。

**代价**：高亮是自绘 Canvas，没有语义节点（刷选本身是视觉辅助，已在选择摘要里用数字表达结果）；逐格绘制在其后每帧最多可见项数量（约 40）个图元，可忽略。

**回滚**：恢复说明行与 `headlineSmall`；`SelectionPaintOverlay` 换回单矩形版本（保留 `paintedRects` 亦可直接取外接矩形）。

## D064 选择菜单：单一 popup、分组表面 + 分割线、无文字标题

**背景**：D062 把分组标题画进簇内、去掉簇间卡片感，但保留了标题行与 `⋮` 的 tonal 圆底。实际使用后确认两点不符预期：触发器被改成圆底按钮（用户没要求改触发控件），标题行仍不是 M3 Expressive 的菜单 item 类型（不参与 `itemShape`、键盘跳过、把菜单撑过一屏）。

**决定**（方案 A）：

1. 触发器恢复普通 `IconButton`（`ToolIconButton`），删除 `TonalToolIconButton`。
2. 菜单仍是**一个** `DropdownMenuPopup`（默认 `surfaceContainer`），所有动作在同一容器内，不拆二级、不换表面。
3. 分组用 `ExpressiveMenuSection`：每组自带 `MenuDefaults.groupShape` 圆角与 `surfaceContainerHigh` 表面，比容器高一级；**不画文字标题**。
4. 组与组之间用 1dp `outlineVariant` 分割线（水平内缩 12dp）分区；「危险操作」前额外 8dp 间距，行文字仍用 `error` 色。
5. 顶部选择摘要行保留（它不是分组标题，是上下文），与首组之间同样用分割线。
6. 只有一组时（例如回收站只有恢复/删除）不套分组表面，避免单簇双层描边。

**代价**：没有文字标题后，「转移 / 编辑 / 信息」的语义只能靠动作名与图标读出；分割线替代了 M3 原生的组间距，属于对 Expressive 形状语言的本地化偏离。

**回滚**：`ExpressiveMenuSection` 改回 `ExpressiveMenuGroup`，删除分割线与表面色，恢复 `SelectionMenuSection.title` 的渲染。

## D065 飞行的第一帧就是格子：矩形插值，裁切窗同步展开

**背景**：D016 第 1 条让飞行全程保持照片宽高比，起点取「格子内的 contain 矩形」。代价条目里已经承认了后果：飞行开始时照片比正方形格子更小。实际观感是点开缩略图后，方框里的图先由「方形中心裁切」变成「照片原始比例 + 留白」，再放大 —— 第一步就跳了一次，横竖图尤其明显（方图恰好没有这个差别，所以一直没被发现）。

根因是三处叠加：`flightRect` 把起点归一到 `containRect(cell, 照片比例)`；绘制方式在飞行开始时由 `ContentScale.Crop` 切成 `Fit`；底层缩略图与顶层解码图都按 `Fit` 画，整个飞行过程都没有"裁切"这件事。

**决定**：

1. 飞行单元从「一个矩形」变成 `FlightFrame(rect, crop)`：`rect` 是画面被画到哪儿，`crop` 是用源图的哪一块填满它。四边同时插值，因此 t=0 恰为格子、t=1 恰为 fit 矩形。
2. `crop` 取「以当前 rect 比例为画面比例的居中窗口」（复用 `centerCropWindow`）。t=0 时它与格子的 `ContentScale.Crop` 是同一个像素集合；t=1 时它 `coversFullPhoto`。中间任一帧满足「窗口像素比例 × 照片比例 = 矩形比例」，即零形变；窗口宽度/高度单调不减，只展开不回卷。
3. 圆角不放进 `FlightFrame`：按钮/返回路径从格子圆角起，下滑路径从手势当前圆角起，两者起点不同，继续由各自的 `clipRadius` 插值。
4. 飞行与落定共用一条栅格化：`CoverThumbnail` 增加 `crop` 参数（非空时优先于 `contentScale`），`ContainImage` 接受 `crop`（静止时为 null 即原来的 fit 行为）。`drawImageCropped` 是唯一入口，所以「格子、封面、解码图」三者的像素可以逐帧对齐。
5. 视频页同改：飞行中封面 `crop` 生效、`mediaRect` 改为填满帧（不再先把视频比例的盒子塞进帧里）；播放器本来就只在落定后启用。
6. 动图（GIF/APNG/WebP/SVG）飞行期间不挂 `AndroidView`：平台 `ImageView` 只能 fit/fill，给不了源窗口，这 300ms 由封面承担，落地后再换成动图。

**代价**：`flightRect` 与 `containRect` 下线，`ViewerPoseTest` 里钉住旧契约的三条断言重写；`contentScale = if (flying) Fit else Crop` 这行代码消失，换成 `crop` 参数，读代码时要靠 `FlightFrame` 的文档理解飞行语义。中间帧会看到裁切窗慢慢"揭开"（全景横图中段只显示约一半宽度），这是连续过渡的必然，不是缺陷。

**回滚**：恢复 `containRect` + 按比例裁切的 `flightRect`，飞行绘制改回 `ContentScale.Fit`，`CoverThumbnail.crop` 与 `drawImageCropped` 变回私有。

---

## D066 关闭时按当前页定位缩略图；已在屏幕内超过四分之三则不动

**背景**：A 进全屏、翻到 B 再关闭，列表仍停在 A。原因不是"没恢复位置"，而是三件事叠在一起：`onClose` 只清 `ViewerSession`（同一个 Activity 里网格一直在组合中，`gridState` 原样保留，没有任何路径会通知它）；关闭飞行的落点 `landingCell()` 在 B 不在组合里时退回 `session.heroCell` —— 那是 **A** 的矩形，于是飞行本身就飞错了地方；`CellBoundsStore` 从不删除回收格子的旧矩形，残留矩形可能恰好落在视口内，让判定与落点都拿到过期数据。

**决定**：

1. **判定口径**：目标缩略图矩形与网格视口矩形的相交面积 ÷ 缩略图面积。两个矩形都已在 `CellBoundsStore` 里（root 空间），不新增量测。视口 = `LazyGrid`/`LazyColumn` 的 root 边界，底部再扣掉浮动底栏 —— 否则一个 80% "可见"但被底栏压住一半的格子会被判成无需定位。
2. **阈值严格**「超过四分之三」：`visibleFraction > 0.75` 不定位，`== 0.75` 定位（`isComfortablyVisible`，`CloseReveal` 测试里钉住 0.74 / 0.75 / 0.7501 三个点）。
3. **不在打开时做快照**：查看器期间网格不可滚动，「关闭时读到的可见度」与「进入全屏前那一刻」是同一个量的两次读取；若这期间布局确实变了（旋转、排序、删除重排），实时读才是对的。快照会引入一类过期 bug，而收益为零。
4. **通道**：`ViewerLandingBridge`（经 `LocalViewerLanding` 注入，不穿透 `AccessHome`/`FavoritesHome`）。请求带 `token`，网格消费后 `complete`，超时方清除 `pending`，因此一次关闭最多被回答一次。没有网格的宿主（外部 `VIEW`）取到 null，行为与改动前一致。
5. **时机**：关闭先锁页（fling 中用 `targetPage`，并 `scrollToPage` + `setIndex` 落定），再判可见度；需要移动时**先**滚动（`scrollToItem` 瞬时 + 等布局 + `scrollBy` 居中）再开始飞行。此刻遮罩 `liveScrim = 1`、整窗不透明，网格的跳变看不见；等飞行开始后再滚，就会看见列表跳一下。
6. **下滑提交分开处理**：`commitDismiss` 的 `startScrim` 常为 0.5，网格已可见。规则是 `startScrim >= 0.98` 才预定位，否则请求标 `scrollNow = false`，网格记下目标，等 `viewerOpen` 变回 false 后再用 `fastEffectsSpec` 的 `animateScrollBy` 收尾。
7. **快速路径**：可见度由 viewer 侧直接读 `CellBoundsStore`（新增 `visibleFraction(pageKey, id)`）。已超过四分之三就完全不走通道，关闭不增加任何帧；只有需要移动时才付 1–2 帧，且隐藏在遮罩后。
8. **落点优先级**：网格应答的矩形 > `resolveCell(当前页)` > （当前页 == 打开时那一页 ? `session.heroCell` : 中央方块）。最后一条是必须的，否则翻页后解析失败会飞回 A。
9. **回收清理**：`items{}` 里 `DisposableEffect(item.id) { onDispose { cellBounds.remove(id) } }`。数据前提被修正后，判定与落点才可信。
10. **按页记录尺寸**：`pageSizes` 记录每个已上屏页面的旋转后尺寸，关闭时用目标页的尺寸算 `crop`，避免"翻页后立刻关闭"用上一张的比例。

**代价**：关闭路径多了一次挂起（超时 48ms、两帧），会推迟飞行起步；下滑关闭多一次飞行后的短滚动（≈180ms）；`revealItemOnScreen` / `revealCenterDelta` 下线（它们编码的是"部分可见即不滚"的旧规则），换成 `isComfortablyVisible` 与 `slotOfFlatIndex`。预测性返回未接入查看器（仍是普通 `BackHandler`），若将来接入，定位必须放在提交处而不是手势中。

**回滚**：`LocalViewerLanding` 置空即回到改动前（`landingCell` 丢掉 `resolved` 分支、恢复 `heroCell` 兜底即可）；网格侧的视口发布与 dispose 清理可独立保留。

## D067 关闭定位改为"窗口正中 + 1dp 死区"，并在翻页时就位

**背景**：D066 落地后实测两点不符预期：关闭动画先播、背景列表随后才移动，且最终停在偏上的位置。第一点是 D066 的等待预算（48ms）短于网格实际所需帧数，超时后 viewer 先行起飞，而网格的定位协程并没有被取消，继续把列表滚过去；第二点是 D066 把"可见度视口"（网格 root 边界扣浮动底栏）同时当成了"定位目标"，于是目标中心比屏幕中心高「底栏高度 / 2」。另外 D066 的 3/4 规则与"必须落在正中"直接冲突：一个 80% 可见但偏上的格子会被判定为"不要动"。

**决定**：

1. **目标口径**：缩略图方块中心 == 窗口中心（全窗，含系统栏区域），缩略图指的是方块本体，不是含文件名的整格。为此新增 `LocalWindowBounds`（root 空间的窗口矩形，由最外层实测）——网格自己的 root 边界不等于窗口，这是"偏上"的根因。
2. **判定口径**：`centeringShiftPx(itemCenterY, targetCenterY, deadband = 1px)`，**只判纵轴**。多列网格里没有任何格子能落在窗口水平中心上，判两轴会让每次关闭都走慢路径。死区内的关闭完全不发请求、不滚动。
3. **3/4 规则下线**：`isComfortablyVisible`、`visibleFraction`、`visibleFractionOf` 与按页记录视口的机制一并删除。净规则是"关闭后当前图恒在窗口正中"，代价见下。
4. **一次到位**：网格先 `scrollToItem(slot)`，读回布局后的矩形，再用一次 `scrollBy` 补足到窗口中心。两次滚动都会 `forceRemeasure`，所以回传的矩形就是下一帧要画的矩形——viewer 拿到答案即可起飞，不需要再等"稳定帧"。等待上限 64ms（约 4 帧 @60Hz），超时即放弃定位，网格保持原地**不追**。
5. **翻页时就位**：`pagerState.settledPage` 每次变化（丢弃打开时那一页）后在遮罩后静默 `publish` 一次，网格把该页缩略图移到窗口中心。关闭时通常已经就位，`land()` 在死区内直接返回，**零等待**。打开一张照片本身不移动列表。
6. **下滑/捏合关闭**保持 D066 的"飞行后定位"，但收尾分档：位移不超过一屏用 `fastEffectsSpec` 动画，超过一屏直接瞬切（长距离扫动比瞬切更难看）。
7. **兜底方块用实测格子尺寸**：目标格已被删除时，飞行落在窗口中央的方块，边长取 `CellBoundsStore.representativeCellSide()`（同页格子等大），落地时不再有尺寸跳变。

**代价**：每次关闭都会把当前图对齐到窗口正中，因此"关闭后的列表位置"与"打开前"不同；打开即关闭时列表也会发生一次**不可见**的位移（位移本身发生在飞行第 0 帧之前，遮罩不透明）。首/末屏与多列水平方向物理上无法居中，接受"尽量"。`heroFit`（viewer 内的只写变量）仍在，与本次无关。

**回滚**：把 `LocalWindowBounds` 换成网格 root 边界、`centeringShiftPx` 换回 D066 的可见度判定，并恢复 `land()` 里的 `visibleFraction` 参数即可；翻页预定位可单独去掉（`LaunchedEffect(session.folderKey, handOff)` 整块），不影响关闭路径。

## D068 打开动画的原位不许出现"无主像素"：格子只在飞行出帧后隐藏

**背景**：D065 修掉"方形裁切跳成照片比例"之后，实测缩略图原位仍有一次短暂白闪（浅色主题；深色主题会是对应的底色）。不是动画太快造成的观感，而是那一段确实什么都没画：`hiddenItemId` 由"会话已存在"驱动，点按同一帧格子就 `alpha = 0`；页面的 `reveal = pagePose != null || transitionSettled` 在飞行首帧之前为 false，整页不绘制；遮罩 `liveScrim` 又是从 0 起。三者叠加 = 缩略图原位露出窗口背景。空窗期等于 `readOrientedImageSize` 的 IO 耗时（通常 2–4 帧），尺寸读失败时走 `settleOpenFlight`、不播飞行，空窗可长达 400ms。另有两处同源白源：飞行层的 `CoverThumbnail` 缺图时按 `placeholderColor`（浅色主题即窗口底色）铺一块会随动画放大的底色；视频页的 `framed` 在飞行中仍画 `backdrop.color` 台面。

**决定**：

1. **隐藏门控下移**：`hiddenItemId` 从"会话存在"改为"飞行已出帧"（`ViewerLandingBridge.flightVisible`，由 `ViewerScreen` 在 `flight != null` 时置真、`onDispose` 复位）。点按到首帧之间格子保持可见；飞行出帧那一帧起才隐藏，而它此时画的与格子几何一致，交接不可见。
2. **飞行层永不画 matte**：`CoverThumbnail` 在 `crop != null`（飞行态）时不画任何 placeholder，缺图就什么都不画（`shouldPaintPlaceholder`）；视频页的台面底色在 `flightFrame != null` 时不画。缺图时由下面的格子顶上，而不是画一块底色。
3. **像素归属契约**：打开与关闭的每一帧，每个像素都必须属于格子、飞行或遮罩之一，不允许出现"三者都不画"的中间帧。这条比"首帧与格子逐像素一致"更强，同时覆盖 IO 慢、解码失败、不播飞行三种情况。

**代价**：打开时仍可能有 1–3 帧"点下去还没动"的静止（IO 读尺寸），但可见的是缩略图本身，读作未响应而不是白闪；打开瞬间有一帧格子与飞行同时存在（几何一致、差异 <1px），这是不断档的代价。`settleOpenFlight` 之后格子会恢复可见，但此时遮罩已不透明，不可见。

**回滚**：`hiddenItemId` 改回 `viewerSession?.currentId`；`shouldPaintPlaceholder` 去掉 `inFlight` 分支；视频页恢复无条件台面底色。

## D069 刷选标记从全屏覆盖层搬进格子

**背景**：多选拖动时出现"错位的金色方框"：框不套住卡片、四角比卡片更方、框的底边落进两行之间的空隙（表现为几条横贯的金线）。同一条信息（哪些格子被刷到）画在卡片内部的部分是对的——勾选标记与选中边框都贴着卡片边——只有覆盖层 `SelectionPaintOverlay` 是错的。

原因是覆盖层做了三件"看起来合理但都错"的事：① 用 `layoutInfo.visibleItemsInfo` 的 `item.offset` 换算到自己的绘制空间，两套坐标系之间少了一次对齐；② 圆角用 12dp/10dp，而卡片是 `THUMB_CORNER_DP = 16dp`，即使偏移为 0 四角也会探头；③ 用的是 slot 矩形（`item.size`，含文件名行），不是缩略图矩形，于是框比图高、底边落进行间空隙。

**决定**：

1. 标记改由每个格子自己画：`CellPaintMark`（10% 洗色 + 内侧 1dp 处 1.5dp 发丝线 + 卡片同款 16dp 圆角），由 `MediaGridCell` / `MediaListRow` 在 `painted` 为真时绘制。列表布局覆盖整行（12dp 圆角，一行就是一张卡）。
2. 标记与勾选标记、选中边框共用卡片的坐标系与剪裁，**不再做任何坐标换算**，因此不受 padding、间距、列数、滚动、文件名开关影响。
3. 淡出仍是 140ms（出现不淡入，与旧行为一致），但动画状态移到格子内部：`active` 变假后每格各自淡出，滚动出去的格子自然不再绘制。
4. 删除 `SelectionPaintOverlay`、`paintedRects` 与随之失去唯一调用者的 `lazySlotOf`（`slotOfFlatIndex` 已是 `flatIndexForSlot` 的逆，功能重复）。

**代价**：每个可见格子多一个 `animateFloatAsState`（目标值不变时不产生动画帧）；一次拖动重组的格子数与旧版同量级（旧版是整块覆盖层重组）。文件名为空时旧版与新版视觉一致，打开文件名后旧版的行间横线消失。

**回滚**：恢复 `SelectionPaintOverlay` 与 `paintedRects`（含 `lazySlotOf`），把 `painted` 参数从两个格子组件上撤掉。

## D070 关闭定位改成"看见就只滚一次"，几何只取测量结果

**背景**：D067 的两段式滚动（先 `scrollToItem` 把格子顶到最上面，再按 `CellBoundsStore` 里的矩形算一次居中修正）在"进入时缩略图就在屏幕中"的情况下会把格子永久留在顶部。原因是修正量取自 `CellBoundsStore`，而它由 `onGloballyPositioned` 喂养；`scrollToItem` 虽然 `forceRemeasure()`，但 `AndroidComposeView.measureAndLayout(node, …)` 只在**没有待处理布局**时才同步派发 `dispatchOnPositionedCallbacks()`，滚动中新格子要组合，回调常被推到下一帧。于是修正量是按"滚动前的位置"算的：点在屏幕中部时 shift≈0，等于不修正，格子就停在顶部；而点在偏上/偏下时会得到一次与目标无关的小位移。翻到很远的图之所以正常，是因为那时格子在缓存里已被 `remove`，`get` 返回 null，代码会等一帧再读到新值。

**决定**：

1. **几何只取 `layoutInfo`**。`revealCell` 计算目标位置时读 `layoutInfo.visibleItemsInfo[index].offset/size` 与 `viewportStartOffset`——这是**测量结果**，`forceRemeasure` 返回时必定是新的，与 positioned 回调的派发时机无关。
2. **看得见就只滚一次**。目标格已在 `visibleItemsInfo` 里时直接 `scrollBy(delta)`，不再有"顶到最上面"的中间态；只有不在视口里才 `scrollToItem(slot)` 再按测量结果修正，两次滚动在同一次协程里完成、同一帧内生效，中间不绘制。
3. **窗口中心的换算基准落到容器**：新增 `gridOriginY`（滚动容器 `positionInRoot().y`）。目标中心 = `window.centerY - gridOriginY - viewportStartOffset`，与 `layoutInfo` 的坐标空间一致。
4. **返回给飞行的矩形仍来自 `CellBoundsStore`**（飞行需要 root 坐标，只有 positioned 回调能提供），但读之前用 `settledRect` 最多等两帧，等的是"值发生变化"而不是固定延时；不需要滚动时零等待。
5. `ViewerScreen.land()` 的 1px 死区判断保留：它只用 root 空间的 `resolveCell` 决定"要不要问"，即使值过期，最坏结果也只是多问一次，不会错误跳过。

**代价**：`revealCell` 依赖 `prefs.layout` 分支取几何（两个 state 类型不同，因此有 `geometryOf`/`viewportStart`/三个滚动函数五个小包装）；真正发生滚动时，返回矩形最多多等 1–2 帧（约 16–33ms，且被不透明遮罩挡住）。

**回滚**：把 `revealCell` 恢复为"`scrollTo` + 按 `CellBoundsStore` 修正"，并移除 `gridOriginY` 与 `ItemGeometry`。

## D071 删除是一笔事务：目录按前缀出索引，写入链路有异常边界

**背景**：直接删除（`DeletePermanently`）与回收站内删除（`DeleteToRecycle` 的"已在回收站"分支）都会闪退，且删除看起来没发生。两条链路在 UI 层是两个 `MediaChange`、两个对话框，但在执行器之后汇合成同一条尾部：`deleteRecursivelyQuiet` → `DiskMutationEffect(removedIds)` → `patchSnapshot` → `persist` → 回 UI。这条尾部有三个问题：

1. `DeletePermanently` 递归删目录，但 `removedIds` 只放了目录本身；索引是一文件一行，子项全留在快照里，之后被写进 `last_snapshot.json`，重启后"复活"。
2. `dispatch` 在 `activity.lifecycleScope.launch` 里，`applyChange` 在 `withContext(IO)` 里，删除路径没有任何 `try/catch`：任何 `IOException`（含缓存 tmp 名冲突）都会杀掉进程，而磁盘可能已经删完。
3. 删除后按路径逐条重写 `favorites.json`（每条一次全量序列化 + 落盘，跑在主线程）。

**决定**：

1. `DiskMutationEffect` 与 `MediaChangeResult` 增加 `removedPrefixes`；`patchSnapshot` 按"等于前缀或 `前缀/` 开头"删除整棵子树（`isUnderAnyPrefix`），兄弟目录 `Trip` vs `Trips` 不会被误伤。
2. `deletePermanently` 接收快照：目录删除成功后把该目录下所有已索引行一并放进 `removedIds`，并把目录放进 `removedPrefixes`。`/`、存储卷根、回收站根一律拒绝（计入 failures，不抛、不清盘）。
3. `applyChange` 自己兜底：磁盘/补丁/缓存任一环抛异常，返回 `error_file_op_failed`，不再向调用方传播；`persist` 收进 `persistMutex`，扫描与补丁共用一个写者；`FileSnapshotCache.write` 用随机 tmp 名且不再回读 tmp。
4. `dispatch` 包一层 `try/catch`：失败给一条提示并 `refresh()`，进程不退出。
5. 收藏改为 `FavoriteStore.removeFiles(paths)` 批量一次写盘，并在 `Dispatchers.IO` 上执行；回收站删除也会清理收藏（以前只有 `DeletePermanently` 清）。
6. 删除成功后按 `removedIds`/`removedPrefixes` 从选择集里剪掉这些 id，而不是在对话框里无条件清空选择——失败时选择保留，可以直接重试。

**代价**：目录删除多一次快照线性扫描（只在删除时）；缓存写从并行变成串行，最坏多等一次 JSON 落盘；删除失败会多一次全量重扫。

**回滚**：去掉 `removedPrefixes` 与前缀判断，`deletePermanently` 收回单参数；`applyChange`/`dispatch` 去掉兜底；收藏改回逐条 `setFile`。
## D072 菜单容器：先有底，再有分组

**背景**：右上角菜单是"分段式"的，组与组之间能看见照片。原因是 `DropdownMenuPopup` 只提供窗口、不画表面（1.5.0 的签名里没有 `containerColor`），而 `ExpressiveMenuSection` 给每个分组各画一块 `surfaceContainerHigh`。于是 header、组间 8dp、上下 4dp 全部透明；分组边界同时用"表面色阶 + 1dp 分割线 + 8dp 空隙"表达三次，分割线正好落在透明带上，像照片上的一道划痕。另外：`复制路径`、`删除空文件夹` 单行成组像孤岛；删除在顶栏和菜单底部重复出现；高度上限取屏高 62%，13 行时把最后一组裁掉一半。

**决定**：

1. `ExpressiveDropdownMenu` 在 `DropdownMenuPopup` 内容外包一层 `Surface`：`MenuDefaults.containerColor`、`MenuDefaults.ShadowElevation`、圆角取 `MaterialTheme.shapes.medium`。不用 `MenuDefaults.shape`——那是 CornerExtraSmall（4dp），会把每个 12dp 的分组圆角切平。
2. 分组表面改用 `MenuDefaults.groupStandardContainerColor`；组间不再画分割线，只留 `MenuDefaults.GroupSpacing`（2dp）+ 危险组前额外 8dp。一个边界只留一个信号。
3. 菜单不再重复顶栏的删除（回收站例外：那里的删除是"永久"，文案必须说出来）。
4. `复制路径` 并进转移组；`删除空文件夹` 只在相册确实为空时出现——两者都不再制造单行分组。
5. 高度上限改为"屏高 − 88dp"（状态栏 + 56dp 顶栏的余量），并加 12dp 容器色渐隐提示可滚动；宽度下限 240dp。header 下的分割线保留（那是摘要与动作之间的层级边界，不是分组的边界）。

**代价**：菜单整体多一层 `Surface`（一层额外绘制）；排序等其它 `ExpressiveDropdownMenu` 调用点同样获得容器，观感统一。校验只做了编译与单测，真机观感待验。

**回滚**：`ExpressiveDropdownMenu` 恢复为直接 `content = content`；分组背景改回 `surfaceContainerHigh`；组间恢复分割线；`selectionMenuSections` 恢复无条件 danger 分组。

## D073 删除的确认与提交分两拍；关闭飞行不再"先白后亮"

**背景**：D071 之后删除链路本身已经有异常边界，但仍有两类症状：① 在"直接删除"上点下去就闪退，且磁盘一行未改；② 从全屏退出时整屏先闪白，落点格子是一个白方块，照片落上去时还跳一下。

帧级证据（576×1280 / 30fps 录屏）：关闭那一拍的整屏平均亮度是 `249 → 168 → 133`，**只用了 2 帧**；关闭期间网格竖直位移恒为 0（不是列表滚动）；与"落位后干净网格"做差分，可见一个**位置固定、四角圆形的白块**——正是落点格子被置空的位置。

三处根因：

1. **确认层同帧换窗**。`confirmDelete = false` 与 `confirmPermanent = true`（或 `onDelete(...)`）写在同一个按钮回调里，等于在一帧内销毁一个 `Dialog` 窗口再创建另一个/起副作用。异常发生在组合期与窗口层，`dispatch` 的 `try` 根本接不到，于是"闪退 + 一条都没删"。上一轮评审曾以"第一层框就弹不出来"排除窗口竞态，但 D071 之后确认流程变成了两层，用户是在第二层崩的，那条排除理由已失效。
2. **整屏台面用弹簧淡出**。台面层 `alpha = liveScrim`，与照片飞行共用一条 `t`；`defaultSpatialSpec` 前段极快，淡出集中在头 80ms，于是"屏幕先白一下、照片还在半空"。它是全屏唯一的不透明表面（浅色主题下就是白，`windowBackground` 也是白），所以看起来像一次无来由的白闪。
3. **隐藏格子的方向反了**。`flightVisible` 本是为打开设计的（D068：飞行出帧后才藏格子），却被复用到关闭，结果落点格子在**整段关闭飞行**里 `thumbAlpha = 0`；格子卡片没有底色，露出网格页的 `surface`，就是那个白方块。

**决定**：

1. 删除的每一步都交给"下一帧"执行：`DeleteCommit`（`None/ChoiceToPermanent/ToRecycle/Permanent`）+ 一个 beat 计数器驱动 `LaunchedEffect`，先让当前表面离开这一帧，再打开下一个表面或发起变更（`ContentGridScreen`、`ViewerScreen` 各一份）。列表/查看器共用同一个枚举。
2. 关闭时台面**一帧撤掉**，不参与插值：先在不透明台面下把网格就位（D066 的滚动仍不可见），再 `liveScrim = 0` 并开始飞行；随后整段飞行里照片下面都是网格。手势关闭同理（手势已经把它淡掉一半，剩余部分不再补一段淡出）。
3. `flightVisible` 只在**打开**时为真（`flight != null && !closing`），关闭全程保留落点格子的缩略图；`GalleryLibrary` 侧注释同步写明这是"落点地板"。
4. `chromeShown` 在关闭时**冻结**为关闭前的状态（`frozenChrome`），不再把 `closing` 当成"显示 chrome"——否则关闭前隐藏了 chrome 的会话会让两条 bar 的内缩在 180ms 里回弹，把照片拖走。（D080 起内缩恒定，`frozenChrome` 已删除。）
5. 落点几何单源：`ViewerLandingBridge.isPending(token)` + `revealCell(isWanted)`，查看器放弃等待（超时）后网格立即停止滚动，不再"飞行已经起飞、列表还在挪"。
6. 删除链路补三处：`deleteToRecycle` 的"已在回收站"分支也过 `isProtectedDeleteTarget`（原来只有 `DeletePermanently` 有）且路径解析不再裸抛；收藏清理改用"`removedIds` ∪ 快照中命中所删前缀的行"（原来只清目录路径，回收站删目录时子文件收藏残留）；`patchSnapshot` 为纯删除加直通路径，少两份全量副本。
7. `dispatch` 改用 `GalleryRuntime.scope`（进程级 `SupervisorJob`）而不是 `activity.lifecycleScope`：用户已确认的删除不该因为一次返回手势被取消；并加四条 `GalleryChange` 日志（start/done/failed/crashed）作为下次排查的锚点。
8. `FileSnapshotCache.write` 改成 `fd.sync()` + 同目录 rename，失败只失败这一次，不抛（缓存写不该让删除报错）；`PredictiveBackDismiss` 的组合期 `movables.getValue` 改成软查表，`ContentGridScreen` 的装饰性协程统一走 `safeLaunch`。

**代价**：确认多等一帧（约 16ms，肉眼不可见）；关闭时台面是硬切而非淡出，观感更"直接"（与打开不对称，是刻意的：打开的渐入是 D068 要的，关闭的渐出就是白闪来源）；`liveScrim=0` 之后 chrome 随之中断，不再有淡出。

**回滚**：确认回调改回同帧写两个状态；`requestClose`/`commitDismiss` 恢复 `liveScrim = lerp(startScrim, 0f, t)`；`flightVisible` 恢复 `flight != null`；`chromeShown` 恢复 `chromeVisible || closing`。

## D074 关闭时格子先清空成"空槽"；拖动条改成按下即抓、相对跟手

**背景**（只读排查见 `rewritem3e/REVIEW-2026-12-12-exit-blank-and-scrubber.md`）：

- 退出动画里"图片→空"的闪烁来自 `hiddenItemId` 由 `flightVisible` 驱动：`LaunchedEffect(flight != null)` 的 body 在组合应用之后才跑，所以"隐藏落点格子"永远比"动画启动"**晚一帧**。而格子本身**没有底色**，清空后露出网格页的 `surface`（浅色下就是白），于是那次"晚一帧"直接表现为白块。
- 右侧拖动条按不住：命中带只有 20dp（距右沿 6–26dp，落在系统返回手势区，全模块没有 `systemGestureExclusion`）；`active = scrubbing || isScrollInProgress` 而 `scrubbing` 只在 `onScrub` 里置位，按下去零反馈；`onScrub(pointerY / trackHeight)` 是**绝对**映射，抓住拇指中段一动内容就跳到手指处；`|dx| > |dy|` 直接 `break` 掉整个手势；列表布局根本没有这根条。

**决定**：

1. `ViewerLandingBridge` 新增 `clearingLandingCell`：`requestClose` / `commitDismiss` 里**与 `closing` 同帧**置 true，`discard()` 与 viewer 的 `onDispose` 归位。它由"用户意图"驱动，不再由"飞行已出帧"驱动，所以不需要等一帧。
2. `hiddenItemId = currentId.takeIf { flightVisible || clearingLandingCell }`：打开仍只认 `flightVisible`（D068 的空窗期保护不变），关闭从第一帧起就清空。
3. 清空后必须有一块**真正的空槽**：`MediaGridCell` / `MediaListRow` 的外层容器加 `background(surfaceContainerHighest, 16dp)`，且必须画在 `thumbAlpha` 的 `graphicsLayer` **外面**——画在里面会被 alpha 一起吃掉，等于又回到白洞。
4. 拖动条：`awaitFirstDown` 后先判"是否落在拇指 ±14dp"（`isInScrubGrabBand`），不落在就**不认领**（不 consume，交给网格）；落在就立刻 `consume` + `grabbed=true`（当帧变宽变色），并按 `grabOffset` 做**相对**映射（`scrubFractionForDrag`），拇指全程贴在手指下。
5. 命中带 20dp → 34dp（向左扩，可见发丝仍在原处）。**不加** `systemGestureExclusion`：Android 每条边的排除预算是 200dp，全高竖条会被整条忽略，只会带来"看起来加了其实没加"的错觉；真正的解法是"只认拇指附近"+ 更宽的带。OEM ROM 若要更强保障，后续可只对"拇指 ±48dp"的动态矩形做排除。
6. 明确**不做** tap-to-position（用户要求）：点轨道空白处不跳转，也不抢手势。
7. 释放语义保持：`finally { grabbed=false; if (dragging) onScrubEnd() }`，拇指位置/日期文案/去重都不动。

**代价**：关闭动画全程落点是一块可辨认的空槽，缩略图在 viewer 移除的同一帧才回来（"空槽→照片"一次跳变，这是"提前清空"的必然）；拖动条只认拇指，按在轨道其它位置没有任何反应（无 tap 跳转的直接结果）。

**回滚**：`clearingLandingCell` 整条链路删掉、`hiddenItemId` 回到只认 `flightVisible`、外层容器的 `background` 删掉；拖动条手势回到"越过 slop 后按绝对位置 scrub"。

## D075 关闭飞行：落点用这张图的占位色，台面按时间淡出

**背景**：实拍 42 帧 / 28fps 的退出（`退出动画问题.mp4`，深色网格）。两件事叠在一起。

1. **落点不像这张图。** D074 把缩略图清成 `surfaceContainerHighest`。深色网格上这块颜色和页面底几乎一样，而且所有格子共用，看不出正在飞回去的是哪一张。第 14–15 帧网格刚露出时，落点一带是一块又暗又平的区域，不是这张图的占位。
2. **飞行闪。** 和第 42 帧的稳定网格比，整屏差值在第 14–15 帧掉得最猛（84.8 → 63.0），平均亮度单帧 +11。下滑提交时 `dismiss` 被清成 0，`liveSwipePose` 同一帧消失，而 `flight` 要等 `land()` 才写上：中间至少一帧照片弹回 fit 矩形。台面则在 `animate` 之前被写成 `liveScrim = 0`，字母盒里的网格是硬切出来的。飞行过程中封面缩略图和解码图各画一次同一扇裁切窗，两张位图的取整对不齐，窗口一动边缘就跳。

**决定**：

1. 关闭格（`clearingLandingCell`）在藏住位图的同时画 `imagePlaceholderColor(path)`，就是缩略图还没解码时那块按路径取的颜色。打开飞行仍只藏位图、底用 `surfaceContainerHighest`：那一次交接是像素对齐的，垫一块浅色会闪（D068）。
2. 下滑提交的同一帧就把 `flight` 设成手指留下的矩形（整张图，不裁），并把 `liveScrim` 设成当时还剩的遮罩。`dismiss` 归零不再把台面先拉回不透明再砍掉。
3. 台面离开走 `closeMatteAlpha`：从接手时的透明度起，160ms 线性走到 0，不跟空间弹簧的 `t`。弹簧前段太快，用它淡台面会在照片还很大时把字母盒清空（D073 的白闪，这次录屏里是一帧硬切）。
4. 关闭飞行只画已经在屏幕上的解码图，不再在下面叠一层封面裁切。视频播放器保持到飞行矩形出现再换成封面，不在 `land()` 等待的那几帧拆掉表面。

**代价**：浅色主题下台面会有大约 160ms 的淡出，而不是 D073 的一帧撤掉；关闭格在飞行期间是一块能认出路径的浅色，缩略图仍在飞行结束、查看器移除的那一帧才回来。打开路径的占位规则不变。

**回滚**：`closingItemId` 与 `imagePlaceholderColor` 的格子分支删掉；`commitDismiss` 恢复「先清 dismiss、等 land、再 `liveScrim = 0`」；`runCloseFlight` 删掉，两个关闭入口恢复各自的 `animate` 且不写台面；`ImagePage` 恢复无条件画封面；视频 `playback` 恢复 `&& !closing`。

## D076 视频播放带跟页面一起出现，不再落地后硬切

**背景**：D051 把播放带放进视频页，三行共 124dp（时钟 40、滑杆 36、倍速加播放 48）。打开飞行的终点按顶栏和动作栏之间的整段高度计算，不含这 124dp。飞行结束那一帧 `playback` 才变成 true，画面突然上移 124dp，播放带以不透明整块出现。1dd34dec1 去掉了落地后再淡入的 120ms，避免空槽，代价是这次硬切更明显。左右滑进视频时，邻页已经按 124dp 把封面垫高，但播放带要等该页变成 current 才组合：空槽先滑进来，滑过一半控件再弹出。控件本身把 48dp 的切换按钮塞进 40dp 行，滑杆压到 36dp，和下面同色的动作栏叠成一块很重的底。

**决定**：

1. 播放带收成两行、96dp。时间放在滑杆两侧（等宽数字，时钟走动时滑杆不左右跳）；播放、倍速、静音、循环同一行，图标用完整的 48dp 点击高度。顶边加一条和其他 docked 栏相同的发丝线。时长还未知时滑杆保持可用的颜色，不再先灰掉再弹成可用。
2. 应用内视频页只要 chrome 还看得见，就画出播放带，包括还没 current 的邻页和打开飞行期间。邻页用静止态，静音和循环跟偏好走。滑进来时控件已经在页面上，不会先空后跳。
3. 打开和之后的 fit 矩形扣掉播放带高度，封面落在最终画面上，不再在落定那一帧往上跳。播放带透明度与顶栏、底栏是同一个值（chrome 淡入 × 打开遮罩 × 下滑淡出），飞行过程中一起出现，落地时已经不透明。
4. 飞行中播放带画在封面下面，缩略图穿过底边时不会被控件切掉。播放器被拆掉之后，带上仍留着刚才的时间和播放状态，关闭时不会闪回 `0:00`。

**代价**：播放带从 124dp 收到 96dp；窄屏上四个倍速可能收进 ButtonGroup 的溢出菜单。隐藏 chrome 时视频仍是一帧变大（SurfaceView 不能每帧改尺寸），播放带像顶栏一样淡出，淡出期间会短暂叠在已经变大的画面上。邻页在变成 current 之前不能拖进度、不能改倍速。

**回滚**：`VideoPlaybackBar` 恢复三行 124dp；播放带只在 `playback && flightFrame == null` 时画；fit 恢复用完整 `mediaHeight`；透明度只跟 `chromeAlpha`，不再乘打开遮罩。

## D077 倍速改成手排的等宽 chip，标签和药丸用同一套宽度

**背景**：D076 起倍速用 `ButtonGroup` + `toggleableItem(weight = 1f)`。在 material3 1.5.0 里，分组给每项一个等分槽位，容器（选中的药丸）和标签的排版却走了两套宽度：实测 1280px 截图，药丸 185px≈71dp、项距 220px≈84.6dp，标签墨迹中心比药丸中心右偏 15～18px（约 6dp），0.5x 与 1.5x 分别选中时偏差一致，不是取整噪声。差值约等于分组自带的 12dp 项间距的一半。`toggleableItem` 不透出 `contentPadding`，应用侧改不了。

**决定**：

1. 倍速行不再用 `ButtonGroup`，改成 `Row` + 4 个 `Box(weight = 1f, contentAlignment = Center)`，标签 `Text(fillMaxWidth, textAlign = Center)`，药丸就是槽位本身（`clip(CircleShape)` + 选中填 `primary`），两层都居中，不再依赖库的内边距。
2. 项间距从分组的 12dp 收到 4dp，让 360dp 屏上四项仍各占约 49dp、14sp 的标签放得下。药丸高 40dp，和原来一致。
3. 语义从分组的 `Role.Checkbox` 改成 `Role.RadioButton` + `selectableGroup()`，因为倍速是单选。
4. 顺手去掉这个文件里已经没有用的 `ExperimentalMaterial3ExpressiveApi` 选择加入。

**代价**：没有了 `ButtonGroup` 的溢出菜单，窄屏或大字号下四个标签会先挤再省略号，不会收进「更多」；D076 里「窄屏上四个倍速可能收进溢出菜单」不再成立。这条改动没有 JVM 单测能覆盖布局，只能靠真机截图复测。

**回滚**：把 `Row` 那段换回 `ButtonGroup` + `toggleableItem(weight = 1f)`，并恢复 `Arrangement`/`Box`/`selectable` 之外的 import。

## D078 启动图标的太阳是整圆裁到地平线，半径 20

**背景**：`28866897d` 的地平线图标里，太阳写成 `M38,54 A16,16 0 0 0 54,38 A16,16 0 0 0 70,54 Z`：两段弧的 sweep 都是 0，两段都向内凹，合出来是带凹边的尖角，不是半圆。目标图（1024px 效果图量到 718×726 的图标区）里太阳是正半圆，直径占图标宽 42.9%，水平居中，底边落在地平线上，顶到基线的高度等于半径；地平线在 52.6%。当前直径 32/108 = 29.6%，只有目标的 69%。

**决定**：

1. 前景和单色层同改成 `M34,54 A20,20 0 0 1 74,54 Z`：一段 sweep=1 的弧，圆心 (54,54)，半径 20，直径 40/108 = 37%。
2. 半径不取目标图的 23（42.9%）。效果图是圆角方，遮罩面积约 0.96×108²；圆形遮罩只有 π×54²≈0.74×108²。同样占图标面积 7.4% 的太阳，在圆里对应半径约 21；取 20 让圆形遮罩下的视觉重量与效果图一致，同时比 r=23 收一圈（圆形遮罩里 43% 显得过重）。
3. 地平线留在 y=54（正中间）。目标图上那 2.6% 的下移判断是效果图投影和圆角带来的测量偏差，不为它挪 1～2dp。
4. 顶点 y=34，横向 34～74，都在 72dp 安全区（18～90）内，圆形、方圆、方形遮罩都不会切到太阳。

**代价**：圆角方遮罩下太阳比效果图小 6 个百分点（37% vs 42.9%），换取圆形遮罩下不过重；在把图标裁到 72dp 安全区的启动器上，太阳占可见宽 56%。

**回滚**：两层 pathData 改回两段 `A16,16 0 0 0` 的写法；或把半径改回 23（`M31,54 A23,23 0 0 1 77,54 Z`）、16（`M38,54 A16,16 0 0 1 70,54 Z`）。

## D079 修正拍摄时间：先选日期和时间，文件没写成就不算改过

**背景**：「修正拍摄时间」这个入口从 D076 之后一直在动作表里，但点下去是 `dispatch(MediaChange.FixTakenAt(paths, System.currentTimeMillis()))`：没有选择界面（`next/` 里没有任何 `DatePicker` / `TimePicker`），把时间直接写成此刻；成功后不弹提示；`writeTakenAt` 的返回值被丢弃，写失败照样把快照里的 `takenAt` 改掉；写完也不通知 MediaStore，而索引的 `takenAt` 取的是 `MediaStore.DATE_TAKEN`，所以下一次扫描会把旧日期写回去。用户侧的表现就是「点了没动静」。

**决定**：

1. 新增 `FixTakenAtDialog`，两步：M3 `DatePicker`（日期，标题用 `action_fix_taken` 自己画，避免 M3 自带文案跟系统语言不一致）→ 确认进 M3 `TimePicker`（时钟比 `AlertDialog` 宽，这里自绘 `Dialog` + `Surface`，外形和 `DatePickerDialog` 一致）→ 确认才提交。初始时间取首项的 `takenAt`，没有就取 `modifiedAt`，再没有取当前时刻。
2. 不新增「上一步」文案：那要动 10 种语言的 `translations.tsv`，代价大于收益。时间步的「取消」是放弃整次修正；要换日期就重开一次。
3. 日期选择器按 UTC 日工作，转换集中在 `dayInUtc` / `combine` 两个纯函数里，并按东八区、纽约、UTC、UTC+14 各测一遍，保证不会因为时区偏一天。
4. `MediaChange.fixTakenAt` 把 `writeTakenAt` 的结果计入失败：写不成、`editor` 为 null、视频，都算失败且**不进 patch**。以前是行里写着新日期、文件里还是旧日期。
5. 成功后 `MediaScannerConnection.scanFile` 通知 MediaStore，让 `DATE_TAKEN` 跟着变，否则改完会被下一次扫描覆盖回去。

**代价**：多一步操作（日期→时间）；多选会被折成同一个时刻（「这些是同一天拍的」场景成立，逐张不同时间不成立）；扫描是异步的，扫描落地前若正好有一次刷新，仍可能读到旧日期，由现有 `ContentObserver` 的去抖刷新兜住。

**回滚**：`onFixTakenAt` 恢复 `(List<String>) -> Unit` 并直接 `dispatch(FixTakenAt(paths, now))`；删掉 `FixTakenAtDialog.kt` 与两个测试文件；`fixTakenAt` 恢复成忽略写入结果。

## D080 隐藏栏体只淡出：媒体视口恒定，点一下画面不再改变位置

**背景**：点屏幕收起顶/底栏，图片和视频会同时变大并移动。根因是两条栏的内边距**参与布局**：`chromeVisible` 变 false 时 `topChromeTarget` / `bottomChromeTarget` 的目标变成 0，`animateDpAsState` 把 pager 的 padding 收掉（视频还走 `snap`），媒体视口从"窗口 − 两条栏"变成整窗，`centeredFitRect` 按新视口重算 → 尺寸变大、中心也移（顶 64dp + 状态栏、底动作栏 + 导航栏，上下不等高），`fitHolder` 再走 165ms 插值，读起来就是"照片一边放大一边滑"。视频页另有一次跳变：`transportInset` 在同一次点击里归零，视口又多出 124dp。

**决定**：

1. `topInset` / `bottomInset` 改成常量（`ViewerTopBarHeight + statusInset`、`barHeight + navInset`），不再读 `chromeVisible`；删掉 `animateDpAsState`、`chromeInsetSpec` 与 `ChromeInsetMs`。
2. 由此 `frozenChrome`（D073）失去存在理由，一并删除：内缩恒定时，关闭飞行天然测量的是同一个视口。
3. 视频页 `transportInset` 恒为 `VideoTransportHeight`（`useSystemVideoPlayer` 时仍为 0），开合飞行的 `reservePx` 也不再读 chrome 状态。播放带本身改为只在 `chromeVisible || chromeAlpha > 0.01f` 时组合——隐藏后它退出组合，否则一条 124dp 的隐形带会继续吃掉点击。
4. 视频页的点击/长按 2x/音量拖动层从"舞台内部"提到"整页"：舞台被 `padding(bottom = transportInset)` 收短，栏体隐藏后这段不能变成点击黑洞。层级保持 媒体 → 手势层 → 播放带，播放带仍在上、自己的区域仍归自己。
5. `chromeAlpha` / `chromeInteractive` 只负责透明度与可点击，不再参与任何测量。

**代价**：隐藏栏体不再让画面变大，上下永远留 matte 色（这是"位置不变"的必然：想更大只能同中心裁切，会丢像素）。视频页底部 124dp 在栏体隐藏后也是黑的，观感上内容不铺满；需要"沉浸式全屏"的人会感到被限制。

**回滚**：恢复 `topChromeTarget` / `bottomChromeTarget` + `animateDpAsState` + `chromeInsetSpec` / `ChromeInsetMs` / `frozenChrome`；`transportInset` 与 `liveTransportPx` 加回 `chromeShown &&`；手势层移回舞台内部；`showTransport` 恢复 `transportInset > 0.dp || chromeAlpha > 0.01f`。

## D081 启动图标太阳半径 20 → 16：按 72dp 安全区校准

**背景**：D078 把半径从 23 收到 20，那个换算按"可见区 = 108 画布全幅"做。App info 页实测（1083×1344）：可视圆直径 206px、太阳宽 114px，占 **55.34%**；`40dp ÷ 0.5534 = 72.3dp`，说明这个渲染器只显示 **72dp 安全区**（图层放大 1.5 倍后由遮罩裁掉外圈）。目标效果图里太阳/图标宽 = **42.9%**，所以成品里的太阳偏大约 30%，"过大"的观感是对的。

**决定**：

1. `ic_launcher_foreground.xml` 与 `ic_launcher_monochrome.xml` 的 pathData 改成 `M38,54 A16,16 0 0 1 70,54 Z`：直径 32 / 72 = **44.4%**，与目标 42.9% 差 1.5 个百分点（相对偏大 3.5%）。
2. 几何不动：圆心 (54,54)、底边压地平线 (y=54)、顶点 y=38，仍在 72dp 安全区内，任何遮罩都不会切到。
3. 不取 r=17：它在 72dp 帧里是 47.2%，相对目标仍偏大 10%，肉眼还是"胖"。

**代价**：在按 108dp 全幅绘制的启动器上（早先那张桌面截图即为该渲染器），同一份图标只占 29.6%，会比 App info 页里小一圈。没有任何半径能同时匹配两种渲染器，这里以系统标准的 72dp 安全区为准。

**回滚**：两处 pathData 改回 `M34,54 A20,20 0 0 1 74,54 Z`。

## D082 图标：太阳与地平线同层，地平线降到 52.8%

**背景**：D081 把太阳收到 r=16 之后，成品仍与目标效果图不像，尤其是"根部"——太阳与海面的交界。把两张图都按"可见 72dp"对齐后逐像素量：目标地平线在 **52.5%**、太阳直径 **43.2%**、顶点 **31.0%**；改前我们是 **50.0%** / **44.4%** / **27.8%**。地平线正好落在圆的直径（最宽处），海面因此读成"半圆"而不是"海平线"，这才是根部不像的主因；太阳又整体偏高 3.2 个百分点。

规范上还有两处硬伤：① 太阳在前景层、地平线在背景层，而自适应图标的两层允许启动器视差/缩放分别平移（这正是 18dp bleed 存在的理由），太阳会从地平线上飘走；② monochrome 层只有一个 r=16 小拱，Android 13+ 主题图标下读不出"日出"。

**决定**：

1. **背景层改成整幅单一海色** `M0,0h108v108h-108z`（`#034BA1`）。它只是"前景被平移时露出来的颜色"，不再承担画面的一半。
2. **天空、太阳、海面全部进前景层，按顺序绘制**：天空 `M0,0h108v56h-108z` → 太阳**整圆**（圆心 54,56，r=15.5）→ 海面 `M0,56h108v52h-108z`。海面把整圆的下半切掉，可见部分永远是真正的半圆（目标图宽/高 = 2.01）；以后调地平线只动海面矩形，形状不会走样。
3. 地平线 **y=56**（52.8%，精确值 55.8），太阳 **r=15.5**（43.1%），顶点 **y=40.5**（31.3%）。天空到 y=0、海面到 y=108，用满 18dp bleed，±18dp 的视差不会露底。
4. monochrome 改成"拱 + 4dp 海平线"（x 30..78），24dp 下也读得出来。
5. 关键线检查：所有内容都在 66dp keyline 圆内（最远点 √(24²+2²)=24.1 < 33）。minSdk=26，不需要 PNG 兜底，`mipmap-anydpi-v26/v33` 结构不动。

**代价**：太阳比 D081 再小 1.3 个百分点（44.4% → 43.1%）；天空与海面都在前景层，前景层面积变大，主题图标切换时差异更明显（但这是"日出"该有的样子）。按 108dp 全幅绘制的启动器上太阳只有 29.5%，仍比 App info 页小一圈，属于渲染器差异。

**回滚**：背景恢复天/海两块矩形；前景只留太阳（`M38,54 A16,16 0 0 1 70,54 Z`）；monochrome 恢复单个拱。

## D083 拍摄时间弹窗：一个窗口、三个状态、固定尺寸

**背景**：D079 的弹窗有日期和时间两步，但用的是 M3 `DatePickerDialog` 的默认形态，切换"选择/手动输入"时卡顿，输入法弹出时更明显。源码层面是四段开销叠在一起：① `DatePicker` L1497 `AnimatedContent` + L1531 `SizeTransform(clip = true)`，每帧同时测量日历（42 格 + 月 pager）与输入态两棵子树；② 对话框窗口是平台默认宽度的 wrap_content，内容每帧变高变矮，窗口就每帧重新居中（两态高度差约 300dp，位移约 140dp）；③ `DateInput.kt` L227 在 `delay(DurationMedium2)`（300ms）后 `requestFocus()`，输入法恰好落在尺寸动画的尾巴上，系统再 resize 一次窗口；④ 日期→时间直接换窗口（销毁 `DatePickerDialog`、新建 `Dialog`），一帧黑加一次重排。另外 M3 1.5.0 把输入态做成了 `internal fun DateInputContent`，应用侧拿不到。

**决定**：

1. **一个 `Dialog`、三个状态**（日历 / 手动输入 / 时钟），`properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)`：窗口铺满，Surface 由我们摆放，平台不再跟着内容改窗口尺寸。
2. **Surface 尺寸固定**（540dp，按 `BoxWithConstraints` 的可用高度封顶），顶对齐。状态切换只换内容，没有任何尺寸动画；键盘出现时是被 `imePadding()` 从底部吃掉，顶边不动，用户正在看的东西不移动。
3. **不用 M3 的模式切换**：`showModeToggle = false`，`title = null`（标题我们自己画），日历态只放日历。切换按钮用现成文案（`action_fix_taken_manual` / `search_back`），不新增"上一步"。
4. **手动输入自己实现**：三个数字输入框，顺序跟随 `DateFormat.getDateFormatOrder`（不同语言年月日顺序不同），`imeAction` 依次 Next/Done，不自动聚焦（不主动拉起输入法）。输入合法与否由纯函数 `typedDateUtc` 判定（拒绝 4 月 31 日、13 月、超出 1900..2100），非法时输入框 `isError` + 提示 + 确认按钮禁用。
5. 钟表态多一个开关"同时改文件时间"（D084），放在钟表下方，用 `HorizontalDivider` 分隔。

**代价**：手动输入比 M3 的单框输入少一个"整体格式"提示（靠上方的 headline 实时回显解析结果）；固定高度让手动输入态下方留白；切换不再有淡入淡出（瞬时替换），读起来会比 M3 生硬一点，但没有任何一帧在做布局。

**回滚**：恢复 `DatePickerDialog` + `DatePicker(showModeToggle = true)` 的两段式弹窗与 M3 自带输入态；删除 `TypedStep` / `typedDateUtc` 与三条新文案。

## D084 拍摄时间：写全 EXIF 时间组，并直接落到 MediaStore

**背景**：`AndroidImageFileEditor.writeTakenAt` 只写 `DateTimeOriginal` 与 `DateTime`，`yyyy:MM:dd HH:mm:ss`、本地时区、秒固定 0。缺的三类是：`DateTimeDigitized`（只读这个标签的扫描器仍显示旧值）、`OffsetTime*`（跨时区或跨 DST 阅读时会差一小时）、`SubSecTime*`（旧小数秒与新秒数矛盾）。另外索引的 `takenAt` 取自 `MediaStore.DATE_TAKEN`，而更新只靠 `MediaScannerConnection.scanFile` 的异步回调，存在被下一次查询抢先的竞态；网格默认按"修改时间"排序，改完拍摄时间不动，用户会以为没生效。

**决定**：

1. 一次写入六个标签：`DateTimeOriginal`、`DateTimeDigitized`、`DateTime` 同一串时间；`OffsetTimeOriginal`、`OffsetTimeDigitized`、`OffsetTime` 用**该时刻**的时区偏移（`exifOffsetLabel`，按 instant 取偏移，DST 前后不同）；`SubSecTime*` 置空删除。
2. 偏移量的格式化抽成纯函数 `exifOffsetLabel(offsetMinutes)`，并按 `+05:45`（尼泊尔）、`-03:30`（纽芬兰）、纽约冬夏、柏林换季各测一遍。
3. 修完直接 `ContentResolver.update` 该行 `DATE_TAKEN`（新增 `updateMediaStoreTakenAt`），再照旧 `scanFile` 兜底；写不动（无全盘权限、行被别人持有）不算失败——EXIF 已经写进去了。
4. 钟表态新增开关"同时改文件时间"：打开时 `File.setLastModified` + `DATE_MODIFIED`（秒）同步，行里的 `modifiedAt` 也跟着走，这样按修改时间排序的网格会把照片挪到新日期。默认关闭，因为它是对文件的第二次改动。
5. 视频仍然计为失败（选择层本来就把视频排除在"修正拍摄时间"之外）；改 mp4 内部时间需要 MediaMuxer 重封装，属另一个决定。

**代价**：每张图多两次 `setAttribute`（几十微秒），`ContentResolver.update` 可能抛 `RecoverableSecurityException`（已 catch，回落到扫描）；打开"同时改文件时间"会让照片在默认排序里跳位，且对同步/备份工具而言是一次内容变更。

**回滚**：`writeTakenAt` 回到两个标签；删掉 `updateMediaStoreTakenAt` 调用与 `setModifiedTime` 参数、开关与文案。
