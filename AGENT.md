# AGENT.md

在本仓库工作的 agent 的操作手册。人也可以读，规则同样适用。

适用分支：`rewrite/material3`。最后核对：2026-12-05，阶段 13 已把 shipping `applicationId` 改回 `org.fossify.gallery`（versionCode 31），**尚未合并 `main`**（D014）。

## 1. 目标

把 Fossify Gallery 完全重写成 Compose Material 3 Expressive 应用。

- `main`：旧应用，只作行为对照。要核对旧行为时读它，不编译它，不把它的类拷进 `next/`。
- `rewrite/material3`：新应用，唯一在开发的代码。
- 新代码只放在 `next/`。Kotlin `namespace` 仍是 `org.fossify.gallery.next`；shipping `applicationId` 为 `org.fossify.gallery`，debug 为 `org.fossify.gallery.debug`。

## 2. 仓库现状

以下是阶段 1 接入访问级别之后的**真实状态**。它与最初任务书的字面要求有差异，差异的原因和代价都记在 `docs/decisions.md`，读那份再动手。

| 项 | 值 |
| --- | --- |
| Gradle | 9.5.1（wrapper） |
| AGP | 9.3.1（`buildSrc/build.gradle.kts` 与 catalog 的 `gradlePlugins-agp`） |
| Kotlin | 2.3.10，AGP 9 内置，不应用 `org.jetbrains.kotlin.android` |
| JDK | 17 |
| compileSdk | 37.1（`compileSdk { version = release(37) { minorApiLevel = 1 } }`） |
| targetSdk / minSdk | 36 / 26，从 catalog 读取 |
| Compose | BOM `2026.11.01`，material3 `1.5.0`，activity-compose `1.13.0` |
| 模块 | 只有 `:next`，`settings.gradle.kts` 只 `include(":next")` |
| `app/` | **不在本分支**，旧代码在 `main` 上完整保留 |
| 旧 workflow | 已删除，只剩 `.github/workflows/rewrite.yml` |
| 当前界面 | 标题 `Gallery`。底栏：相册 / 全部 / 收藏 / 照片。相册首页可进入搜索、安全锁、设置。设置是分类首页（外观 / 浏览 / 查看 / 安全 / 数据）加子页：外观含主题预览、调色板六档、深浅色三档、十一项语言与日期格式；主题色子页含壁纸色、甜点/自然/梦幻/Pride 预设与自定义 HEX；浏览调底栏 2–4 项；查看接查看器手势与视频开关；安全进既有锁页与系统权限；数据含按类别导入导出（收藏媒体 txt、收藏文件夹与各项设置 json，或打进同一 zip）、清缩略图、诊断开关与导出诊断。主题与语言改完立即生效（语言会 `recreate`）。加载优先级只有阶段 2 扫描。导入导出不含旧 `gallery.db`，也不含照片配置/隐藏/排除/锁。六把锁（整个应用、隐藏项、排除项是否可见、删除、收藏、照片配置）存在 `filesDir/userdata/locks.json`。生物识别用 AndroidX Biometric，并且必须另存备用 PIN 或图案。解锁状态只在当前进程；隐藏项解锁后显示 5 分钟。关锁时相册、全部、收藏、照片与未加锁相同，项目不从索引快照删除。搜索按当前快照的显示名过滤，不另建索引。内容网格可打开查看器；多选支持分享/删除进回收站/复制移动/收藏等；相册长按可收藏文件夹；相册末尾有回收站。写操作走 `MediaRepository.applyChange`，删除类变更在删除锁打开时要先解锁。查看器不调用 `refresh()`，也没有幻灯片。下拉刷新只调 `refresh`。权限字符串只在 `access` 包解析。外部 `VIEW` / 相机回看只打开解析出的那一个文件。不提供打开系统相机与动态「相机」快捷方式。`PICK` / `GET_CONTENT` 用 FileProvider 返回所选路径。`EDIT` / `CROP` 以及查看器里的「编辑」打开图片编辑器（滤镜、裁剪、旋转、改尺寸、翻转、画笔、马赛克、模糊、撤销）。另存到同目录、`ACTION_CREATE_DOCUMENT`，或覆盖原图。两种保存都写回进入时读到的非尺寸 EXIF；像素已按 Orientation 摆正，保存时 Orientation 写成 1。视频显示「无法编辑视频」并结束这次编辑。工作图最长边 2048。没有新增编辑库。系统设置入口打开同一设置页。桌面小部件绑定一个文件夹，只用自动封面，目录删除后显示空状态。启动图标只有一个自适应图标，API 33 起用 monochrome 层跟随动态颜色；主题由 `ThemeManager` 驱动（壁纸动态色或 MaterialKolor 预设） |

`buildSrc` 现在只有 AGP 依赖、没有源码；根 `build.gradle.kts` 仍对 ksp / detekt 做 `apply(false)`，没有对应配置，属无害的空声明。这两处要清理时单独提交，不要顺手改。

## 3. 硬规则

1. **一次只做一个阶段，做完就停。** 不要把后面阶段的代码、入口、占位界面提前写进来。
2. **每个阶段结束时 CI 必须绿**：`:next:testDebugUnitTest` 与 arm64 `:next:assembleRelease` 真实执行并通过，并上传 release artifact。不许跳过测试、不许加 `-x`、不许把失败改成忽略。
3. **契约冻结。** `docs/contracts.md` 里的类型名、字段名、键名、语义，后续阶段不得改动。契约做不到就停下来报告，不要改测试来迁就实现，也不要另开一条数据路径。
4. **依赖只追加。** 往 `gradle/libs.versions.toml` 加条目，不改已有版本号。唯一已生效的例外是 AGP 9.3.1（D001）。
5. **不依赖 `org.fossify:commons`**，不引入 Oxygen Classic 的自绘对话框、菜单、滚动条、选中态、色板、页面动画。
6. **不引入 Room、Detekt、ViewBinding**，除非某个阶段的契约明确需要。阶段 1 明令禁止 Room。
7. **界面文案用中文。** 每个新界面都要能说清它读的是哪一份快照。
8. **提交说明用 HEREDOC**，写清为什么这一阶段算完成，不写「update files」。不提交密钥。
9. **不 force push `main`，不合并到 `main`**，除非用户在当次任务里明确要求（阶段 13）。
10. **不在仓库里写国内镜像**，依赖走 Google 与 Gradle 官方源。

## 4. 构建与验证

本地需要 JDK 17，Android SDK 需含 `platforms;android-37.1`。只有 36 或 35 时，不要为了某个阶段去装 SDK，报告「本地 SDK 不足，以 Actions 为准」即可。

本地快速验证（不产出 release APK）：

```bash
./gradlew :next:testDebugUnitTest --stacktrace
```

arm64 release（需签名环境变量或根目录 `keystore.properties`）：

```bash
./gradlew :next:assembleRelease -PABI_SPLITS=true -PABI_TARGET=arm64-v8a --stacktrace
```

产物在 `next/build/outputs/apk/release/gallery-next-*-arm64-v8a-release.apk`。applicationId 为 `org.fossify.gallery`（无 `.debug` 后缀）。签名变量：`SIGNING_STORE_FILE`、`SIGNING_KEY_ALIAS`、`SIGNING_KEY_PASSWORD`、`SIGNING_STORE_PASSWORD`。

CI 是 `.github/workflows/rewrite.yml`：push / PR 到 `rewrite/material3`。命令为 `:next:testDebugUnitTest` + `:next:assembleRelease -PABI_SPLITS=true -PABI_TARGET=arm64-v8a`，**不**打 debug APK；artifact 名为 `gallery-next-arm64-v8a-release`。无仓库签名密钥时用临时 CI keystore（不可用于升级覆盖正式签名包）。Runner 上用 `GRADLE_OPTS` 把堆降到 4096m；根 `gradle.properties` 仍是 `-Xmx8192m`，**不要改它**。

单元测试默认放 JVM、不碰 Android 框架。需要 Robolectric 或 instrumentation 时先说明理由再引入。

## 5. 代码约定

- 包根 `org.fossify.gallery.next`，按职责分包（`access`、`index`、`media`、`files`、`userdata`、`security`、`browse`、`viewer`、`system`、`backup`、`editor`、`ui`），目录结构见 `docs/architecture.md`。
- **路径是唯一主键**：规范化后的绝对路径。任何新表、新缓存、新内存集合都用它做键。
- **快照不可变，UI 只读。** 扫描只能由 `MediaRepository` 发起，界面不许直接查 MediaStore 或遍历磁盘。
- **先纯函数，后界面。** 排序、过滤、分组、路径规范化、锁到期这类逻辑写成不依赖 Android 的函数，并配 JVM 单测。
- Compose 用 Material 3 组件与 `MaterialExpressiveTheme`；不做自绘皮肤。一个 Activity 承载导航。

## 6. 阶段与完成定义

`docs/roadmap.md` 是阶段表和当前状态。一个阶段算完成，需要同时满足：

- 该阶段「通过线」里的每一条都成立；
- CI 绿，且测试是真的跑了；
- 没有提前放出下一阶段的入口；
- 报告包含：分支 URL、提交哈希、Actions 链接与结论、改动摘要、偏离项（若有）。

报告里如果有和任务书不一致的地方，明确写「偏离 + 原因 + 代价」，不要埋在一句话里。

## 7. 文档维护

| 变化 | 更新 |
| --- | --- |
| 新增或修改契约 | `docs/contracts.md` |
| 分层、目录、存储位置变化 | `docs/architecture.md` |
| 与任务书不同的决定 | `docs/decisions.md`，追加一条，编号递增 |
| 阶段完成 | `docs/roadmap.md` 的状态列 |
| 规则变化 | 本文件 |
| 新增或修改界面文案 | `tools/i18n/translations.tsv`，再跑 `python3 tools/i18n/build.py`；规范见 `docs/i18n.md` |

文档只写当前事实，不写「计划中可能」。计划放 `docs/roadmap.md`。
