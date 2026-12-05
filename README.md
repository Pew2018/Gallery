# Gallery（重写）

Fossify Gallery 的完全重写：Compose、Material 3 Expressive、GPL-3.0。

| 分支 | 内容 |
| --- | --- |
| `main` | 旧应用。只作行为对照（功能、图片编辑器），不再开发。 |
| `rewrite/material3` | 新应用。唯一在开发的分支。 |

- 新代码全部在 `next/`，包名 `org.fossify.gallery.next`。
- debug 变体是 `org.fossify.gallery.next.debug`，可与旧应用并排安装。
- 当前状态：**阶段 0**，可安装的空壳。没有权限、没有索引、没有相册网格、没有查看器、没有编辑器。

## 构建

需要 JDK 17，以及含 `platforms;android-37.1` 的 Android SDK（Compose 1.13 的 AAR 要求，原因见 `docs/decisions.md` D001）。

```bash
./gradlew :next:assembleDebug
./gradlew :next:testDebugUnitTest
```

CI 是 `.github/workflows/rewrite.yml`，在 push 到 `rewrite/material3` 或以该分支为 base 的 PR 时运行上面两条任务。

## 文档

| 文件 | 内容 |
| --- | --- |
| `AGENT.md` | 在本仓库工作的规则、命令、报告格式。先读这个。 |
| `docs/roadmap.md` | 阶段表、通过线、当前状态。 |
| `docs/contracts.md` | 冻结的类型、字段、键与路径规则。 |
| `docs/architecture.md` | 分层、数据流、存储位置。 |
| `docs/decisions.md` | 与最初任务书不同的决定及其代价。 |

## 许可

GPL-3.0，见 `LICENSE`。
