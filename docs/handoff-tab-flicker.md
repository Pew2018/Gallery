# 交接：底栏切回最左 tab 时「动画结束后旧页闪一帧」

> 接收方注意：**不要凭"常见的过渡 bug 应该怎么修"直接改代码**。本文 §3 记录了两轮基于假设的修法，都没解决问题，代价是两次构建和两轮真机验证。请从 §5 的实验开始，先拿到证据再动手。

- 仓库：`Gallery`（https://github.com/Pew2018/Gallery）
- 分支：`rewrite/material3`
- 当前 HEAD：`20c91dfda`（已 push）
- 构建：`./gradlew :next:testDebugUnitTest --console=plain`（约 298 个纯 JVM 用例）
- 产物：CI（`.github/workflows/rewrite.yml`）在 push 时产出 `gallery-next-arm64-v8a-release.apk`

---

## 1. 问题（唯一剩下的一个）

**复现**：App 在 Photos 或 Favorites（底栏非最左 tab），点底栏最左的 **Albums**（或从系统返回手势回到最左）。

**预期**：过渡动画正常播放，结束后稳定显示 Albums。

**实际**：过渡动画本身正常（交叉淡入 + 滑动，**附图1 是动画中间的正常样式，不是 bug**）。但**动画播完后、或最后一帧**，旧 tab（C 选项）的**页面画面**在 Albums 上闪现一帧，然后消失（**附图2 是稳定态，可对比**）。

**关键判据（请保持）**：

- 闪的是**页面内容**，不是底栏胶囊。底栏选中态的硬切已单独修过（D031），修完闪还在 → 说明主因不在底栏。
- 不是白屏/黑屏。旧录屏逐帧亮度统计（YAVG）在过渡区间平滑、无尖峰。
- 闪的持续时间约 1–2 帧（手机拍摄 28.7fps 的录屏里能捕捉到，说明实际持续约 16–33ms）。
- 只在**切回最左 tab** 时出现；切到其它 tab 未观察到。

---

## 2. 代码地图（按阅读顺序）

| 文件 | 职责 | 关键位置 |
| --- | --- | --- |
| `next/src/main/java/org/fossify/gallery/next/ui/PredictiveBackDismiss.kt` | 层级/页面切换 + 预测返回 | `PredictiveBackDestinationLayers`（470 起）、`AnimatedContent`（634–656）、`chromeDestination`（541 附近）、`snapEnds`（491 / 525–538）、`revealedParent`（545）、`shouldComposeDismissForeground`（450–453）、`PredictiveBackUnderlay`（699 起） |
| `next/src/main/java/org/fossify/gallery/next/ui/ShellMotion.kt` | tab 切换的 `ContentTransform` | `destinationChangeTransform`（88）、`sharedAxis`（131）、`shellTween`（23）、`SHELL_MOTION_MS = 250`（21） |
| `next/src/main/java/org/fossify/gallery/next/ui/GalleryChrome.kt` | 底栏 | `GalleryBottomBar`（106 起） |
| `next/src/main/java/org/fossify/gallery/next/NextActivity.kt` | 导航状态 / 页面内容 | `destination`（219）、`navigateTo`（1409）、`navigateUpFromDestination`（1449）、`rememberContentViewPrefs`（746–751）、`PredictiveBackDestinationLayers` 调用（701 起） |
| `next/src/main/java/org/fossify/gallery/next/ui/GalleryBackNav.kt` | 返回目标解析 | `resolveNavigateUp`（102）、`historyAfterNavigate`（131） |

**已用代码验证的时序（点底栏场景）**：

1. `onSelect(Albums)` → `navigateTo(Albums)`：`destinationHistory = historyAfterNavigate(...)`（primary tab → `emptyList()`）、`destination = Albums`，都是同步的 `mutableStateOf` 赋值。
2. `PredictiveBackDestinationLayers` 的 `AnimatedContent(targetState = destination)` 播放 `ShellDestinationMotion.PrimarySharedAxis`。
3. `chromeDestination` 对同级 tab（`cardExit = false`）等于 `destination`，所以底栏选中态同帧切换。
4. `resolveNavigateUp(Albums, emptyHistory)` 返回 `null`（最左 tab 无父页）→ `underlayParent = null` → `revealedParent = null` → **不会因为有 underlay 而重复组合旧页**。
5. `rememberDestinationMovables` 用 `movableContentOf` 为每个 destination 保留状态；动画期间 Photos 与 Albums 各是一份 movable content，动画结束后 Photos 的退出页被移除。

---

## 3. 已经改过、但**没有**解决问题的两轮（不要重复）

### 3.1 D031：底栏选中态硬切 → 插值（**没解决**，但改动保留）

- 改动：`GalleryChrome` 把 `if (active) FilledTonalIconButton else IconButton` 统一为同一个 `FilledTonalIconButton`，容器色/内容色/圆角用 `animateColorAsState` / `animateDpAsState`（200ms）、图标 `Crossfade`；`PredictiveBackDismiss` 的 `chromeDestination` 在 `scrubbing && siblingParent != null` 时提前切到目标 tab。
- 为什么没解决：**它修的是底栏胶囊，而真机反馈闪的是页面内容**。用户在看到修复后明确指出「图1 是正常样式」，闪的是「C 选项的画面」。
- 保留理由：插值本身是正确的（消除硬切），且不影响其它路径；但**不要把它当作本问题的修复**。

### 3.2 D032：fade 时序（**没解决**）

- 背景：`sharedAxis` 的 fade 当时用 `shellTween()`（250ms），与 250ms 滑动同长，`fadeOut` 最后一刻才归零。假设是「收尾移除退出页时 alpha 残留闪一帧」。
- 改动：恢复 D017 规定的 `tween(90ms, delay = 50ms, LinearEasing)`，让淡出在 140ms 完成，剩余 110ms 两页都稳定。
- 为什么没解决：真机验证后闪仍在。**说明不是 fade alpha 残留**，不能再用「调 fade 时长」的思路。
- 保留理由：90+50ms 本就是 D017 的设计，恢复它没有副作用；但**它不是本问题的解**。

> 教训：这两轮都是「先假设、再改代码、再真机验证」。正确顺序应该是 §5 的实验先给出证据。

---

## 4. 已经排除的（有依据，不是猜）

1. `snapEnds` 只写不清：D029 已修（`destination` 离开锁存目标时清空）。
2. `siblingUnderlayTranslationX(1f, w, exit)` 在提交帧为 0：位移连续，不跳。
3. `siblingTabAlpha = 1f`：同级滑动不做透明度，收尾不会变亮。
4. 逐帧亮度无尖峰：不是白闪/黑闪。
5. 底栏选中态硬切：D031 已修，闪仍在 → 主因不在底栏。
6. fade alpha 残留：D032 已修，闪仍在 → 主因不在 fade 时长。
7. 最左 tab 的 `parent` 为 null（`historyAfterNavigate` 清空 history + `resolveNavigateUp` 返回 null）→ **不是 underlay 重复组合旧页**。
8. 点底栏时 `snapEnds` 为空、`transitionSpec` 走 `PrimarySharedAxis`（250ms），不是 Snap。

---

## 5. 必须先做的实验（先拿证据，再改代码）

### 实验 A：确认闪的是「AnimatedContent 的退出页」

临时把退出页变得显眼，重放同一条路径：

- 在 `PredictiveBackDestinationLayers` 的 `AnimatedContent` content 里，给**非当前 destination**（即退出页）的容器加红色边框或半透明红色背景（临时代码，验证后删）。
- 如果闪的那一帧是红色 → 确认是退出页被多渲染/重新布局。
- 如果闪的是正常内容色 → 退出页假设不成立，转实验 C。

### 实验 B：确认是不是退出页的「移除时机」

把 `destinationChangeTransform` 的 `initialContentExit` 临时换成 `ExitTransition.None`（退出页立即消失，不做 fade/slide）：

- 如果闪消失 → 是退出动画的收尾问题（移除时机 / 重新布局）。
- 如果闪还在 → 与退出动画无关，转实验 C。

### 实验 C：确认是不是 `movableContentOf` 的状态移动

`PredictiveBackUnderlay` 只在 `revealedParent != null` 时组合旧页。当前最左 tab 的 `revealedParent` 为 null，理论上不该出现；但要验证「切换前后 movable content 是否被移动」：

- 在 `PredictiveBackUnderlay` 的进出、`rememberDestinationMovables` 的 `movableKeys` 变化处各加一条 `Log.d`（带 `Choreographer.getInstance().frameTimeNanos`），复现后抓 logcat，看闪的那一帧前后是否有 underlay 组合/移除或 movable 重新插入。
- 或者临时让 `revealedParent` 恒为 `null`，看闪是否消失。

### 实验 D：确认是不是 `ContentViewPrefs` 晚到

`rememberContentViewPrefs`（`NextActivity.kt:746-751`）缓存未命中时先返回 `null`，调用处回退 `ContentViewPrefs()` 默认值；DataStore flow 到达后换成真实布局（列数/列表模式）。

- 在 `layerPrefsState` 的 `null → 非 null` 变化处加 `Log.d`，看是否正好落在闪的那一帧。
- 或者：先进入一次 Albums（让 prefs 进缓存），再切走再切回，看闪是否消失。**如果「第二次切回不闪」→ 高度怀疑候选 D。**

### 实验 E：60fps 系统录屏 + 逐帧

手机拍摄只有 28.7fps，容易漏帧。用系统录屏：

```bash
adb shell screenrecord --bit-rate 20M --time-limit 6 /sdcard/flicker.mp4
adb pull /sdcard/flicker.mp4
ffmpeg -i flicker.mp4 -vsync 0 frames/f_%03d.png
```

逐帧看闪的那一帧**具体是什么**：旧页的完整画面？半透明叠影？某个局部（缩略图/标题）？这决定候选方向。

### 实验 F：二分法（最后手段）

按顺序临时禁用，定位层级：

1. 禁用 `movableContentOf`（用普通 content）→ 闪是否消失？
2. 禁用 `PredictiveBackUnderlay` → 闪是否消失？
3. 把 `AnimatedContent` 换成 `Snap`（无动画）→ 闪是否消失？

---

## 6. 候选假设（按当前证据排序，待实验验证）

| # | 假设 | 对应实验 | 若成立，修法方向 |
| --- | --- | --- | --- |
| A | `AnimatedContent` 收尾移除退出页时，退出页被重新布局/绘制了一帧（白色 surface 盖住进入页） | A / B | 让退出页在移除前不可见（`ExitTransition.None` 或缩短 exit）；或改用 `contentKey` + 显式移除时机；参考 D019 的「整幅滑动、不淡出」方案 |
| B | `movableContentOf` 的内容在退出页与 underlay 之间「移动」，触发一帧重组 | C / F | 切换期间不复用同一 movable；或给 `AnimatedContent` 指定稳定 `contentKey` |
| C | 目标 tab 的 `ContentViewPrefs` 晚到，动画末尾换了一次布局 | D | 预取 `ContentViewPrefs`；或动画期间冻结布局，落位后再应用 |
| D | 旧页缩略图/媒体 dispose 的回调在下一帧触发重绘 | E / F | dispose 时取消回调；或延迟释放到动画结束之后 |

**不要在实验前直接改代码。** 每个候选都有对应的实验，先看证据。

---

## 7. 硬约束

1. 不要引入第二套手势识别（`detectTapGestures` / `transformable`）。
2. 不要动 `DecodedMedia` 的 2048 解码上限（D029 已知债务）。
3. 不要动详情面板（`settleSheetTarget` 能返回 1 是另一个已知问题）。
4. 每次只改一处，跑 `:next:testDebugUnitTest`（当前全绿）；纯函数改动补单测。
5. 行为变更写 `docs/decisions.md`（编号只增不改）。
6. 提交用仓库现有的 Conventional Commits 风格，正文写清「为什么」。
7. 提交身份：仓库未配 `user.name/email`，用 `git -c user.name="Patrick" -c user.email="patrick@Patricks-MacBook-Pro.local" commit ...` 与历史一致。
8. 网络：访问 GitHub 需要代理/VPN，时通时断；push 失败先重试，仍失败再让用户处理。

---

## 8. 验收标准（可测量）

| # | 操作 | 通过条件 |
| --- | --- | --- |
| 1 | 从 Photos 点底栏回 Albums | 250ms 过渡动画正常；动画结束后**不再出现任何旧页画面**（逐帧检查落位后 100ms 内无旧页像素） |
| 2 | 从 Favorites 用返回手势回 Albums | 同上；底栏胶囊随手势渐变，无硬切 |
| 3 | 重复 1、2 各 5 次 | 不闪、不跳、不重复播放动画 |
| 4 | 冷启动后首次进入某 tab 再切回 | 与第 3 次之后的表现一致（用于排除 `ContentViewPrefs` 晚到） |
