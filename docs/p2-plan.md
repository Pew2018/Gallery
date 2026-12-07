# P2 阶段方案：动效收尾与视觉细节

> 编写日期：2026-12-07。基于 `07-assets` 文档 §11（动画总表）、§13（视觉 token）与当前代码实测。
> 原则：只做「有文档依据 + 有真实差距 + 可纯函数验证」的项；不做无规格依据的猜测。

---

## 一、现状盘点

文档 §11.1 列出 9 项动画。逐项对当前代码核对：

| # | 文档场景 | 文档参数 | 当前状态 | 结论 |
| --- | --- | --- | --- | --- |
| 1 | 查看器缩放 | 300ms Decelerate | `ZOOM_ANIM_MS=300` + `ZoomDecelerateEasing` | ✅ 已对齐 |
| 2 | 布局回位 | 165ms Decelerate | B7：`PAN_CLAMP_MS=165` + `decelerate` | ✅ 已对齐 |
| 3 | 拖拽关闭结算 | 150ms fmj/fmk（450px/s 切换） | `DISMISS_SETTLE_MS=150` + 双贝塞尔 | ✅ 已对齐 |
| 4 | 详情面板吸附 | 225ms fmk | B4/B8：`DETAILS_SHEET_SETTLE_MS=225` + `FastDismissEasing` | ✅ 已对齐 |
| 5 | **程序化翻页** | **600ms AccelerateDecelerate** | `pagerState.animateScrollToPage()` 用 Compose 默认 spring | ❌ **未对齐** |
| 6 | **Tooltip 出现** | **300ms + 可选 500ms 延迟，`1-(1-t)^5`，scale 0.8→1.0** | 全项目无 Tooltip | ❌ **未实现** |
| 7 | **引导 Ken Burns** | **10s AccelerateDecelerate，scale 1.0↔1.1，随机 pivot** | 幻灯片只有 None/Slide/Fade | ❌ **未实现** |
| 8 | 商品尺寸切换 | 200ms fast_out_slow_in | — | ⛔ 商店功能，本应用无对应界面 |
| 9 | 位置面板转场 | 300ms + 75ms fade | — | ⛔ 商店功能，本应用无对应界面 |

视觉 token 差距（§13）：

| 项 | 文档值 | 当前值 | 位置 |
| --- | --- | --- | --- |
| 网格内边距 | 16dp（`photos_theme_padding`） | **8dp** + spacedBy 6dp | `ContentGridScreen.kt:694` |
| 卡片高度 | 3dp（`gm3_sys_elevation_level2`） | 6dp（搜索钮 shadowElevation） | `GalleryChrome.kt:108,140` |

---

## 二、P2 范围

### 要做的（4 项）

| 编号 | 内容 | 规模 | 依赖决策 |
| --- | --- | --- | --- |
| **P2-1** | 程序化翻页 600ms AccelerateDecelerate | S | 否 |
| **P2-2** | PhotosTooltip（300ms + 500ms 延迟 + 五次缓出 + scale 0.8→1.0） | M | 否 |
| **P2-3** | Ken Burns 幻灯片模式（10s，scale 1.0↔1.1，随机 pivot） | M | 需确认（新增第 4 种幻灯片动画） |
| **P2-4** | 网格内边距 8→16dp | S | 需确认（影响列数观感） |

### 明确不做的（附理由）

| 项 | 理由 |
| --- | --- |
| EdgeEffect / overscroll 拉伸物理 | 文档 §14.1 已确认 13 处全是 SDK 31 兼容包装器，**无自定义物理** |
| Filmstrip（查看器底部缩略图条） | 文档 §2 的 8 个控件规格里没有 filmstrip；`DragToDismissInFilmstripMixin` 的 "filmstrip" 指的是 pager 本身。新增需新组件 + 与 pager 双向同步，成本 L、收益低 |
| Google Sans 字体 | 19 个字体文件是 Google 专有资产，与 P1-7 的 drawable 属同一许可证问题（仓库已公开）。保持系统字体 |
| 双击 5× | D023 已决定维持 Fossify 1:1，不推翻 |
| 关闭结算 rotation + 1.25 过冲 | D015 显式否掉，无新依据不改 |
| Lottie 资产（45 个） | 专有资产 + 需引入 Lottie 运行时；本应用无对应动效场景 |

---

## 三、逐项方案

### P2-1 程序化翻页 600ms AccelerateDecelerate

**当前差距**

`ViewerScreen.kt:565` 幻灯片「滑动」模式：

```kotlin
SlideshowAnimation.Slide -> pagerState.animateScrollToPage(page = next)
```

`animateScrollToPage` 不传 `animationSpec` 时用 Compose 默认 spring（约 300–400ms，带轻微回弹）。文档要求 **600ms + AccelerateDecelerate**（先加速后减速，中点最快，无回弹）。

**改动**

1. 新增纯函数（`viewer/ViewerSettle.kt`，与现有缓动同文件）：

```kotlin
/**
 * AccelerateDecelerateInterpolator: (cos((t+1)·π) / 2) + 0.5。
 * t=0 → 0，t=0.5 → 0.5（速度最大），t=0.75 → 0.8536，t=1 → 1。
 * 关于中点对称，无过冲。
 */
fun accelerateDecelerate(t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    return (cos((p + 1f) * PI.toFloat()) / 2f + 0.5f).coerceIn(0f, 1f)
}

/** 程序化翻页时长（文档 §11.1）。 */
const val PROGRAMMATIC_PAGE_MS = 600
```

2. 新增 `Easing` 包装（`ViewerScreen.kt` 私有常量）：

```kotlin
private val AccelerateDecelerateEasing = Easing { accelerateDecelerate(it) }
```

3. 调用点改为：

```kotlin
SlideshowAnimation.Slide -> pagerState.animateScrollToPage(
    page = next,
    animationSpec = tween(PROGRAMMATIC_PAGE_MS, easing = AccelerateDecelerateEasing),
)
```

**单测**（`ViewerSettleTest`）：`accelerateDecelerate(0)=0`、`(1)=1`、`(0.5)=0.5`（中点进度过半但速度最大，不是 1）、`(0.75)=0.8536`、`(0.25)=0.1464`、对称性 `f(t)+f(1-t)=1`、越界 clamp。

**验收**：幻灯片滑动模式单次翻页约 600ms；录屏核对无回弹（原 spring 的末段回弹消失）。

**风险**：低。仅影响幻灯片滑动模式，不影响手滑翻页。
**规模**：S（约 15 行 + 4 条断言）。

---

### P2-2 PhotosTooltip

**当前差距**

全项目无 Tooltip。`GalleryChrome.kt:51` 的 `ToolIconButton` 是**纯图标无文字**按钮，被 8 处复用（`FolderListHome` 4 处、`ContentGridScreen` 3 处、`SecurityScreens` 2 处），只靠 `contentDescription` 供读屏。视觉用户无文字提示。

文档 §11.2 给的规格：

> `photos.tooltip.Tooltip$TooltipBehavior`：scale 0.8→1.0，300ms，五次缓出（`1-(1-t)^5`），`playTogether`，可选 500ms 延迟。

**改动**

1. 纯函数（`ui/TooltipMotion.kt` 新建）：

```kotlin
/** 五次缓出 1-(1-t)^5（文档 §11.2 TooltipBehavior）。 */
fun quintOut(t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    val inv = 1f - p
    return 1f - inv * inv * inv * inv * inv
}

const val TOOLTIP_SHOW_MS = 300
const val TOOLTIP_DELAY_MS = 500L
const val TOOLTIP_START_SCALE = 0.8f
```

2. 新增 `PhotosTooltip` composable（同一文件）：包住任意 `content`，长按 500ms 后浮现气泡；气泡用 `graphicsLayer { scaleX/scaleY = lerp(0.8f, 1f, quintOut(t)); alpha = t }` 做 300ms 入场；松手/超时/点击外部消失。

3. 接入 `ToolIconButton`：加可选 `tooltip: String? = null` 参数，非空时用 `PhotosTooltip` 包裹。**不传时行为完全不变**（零回归）。

4. 首批接入 3 个高频位置（其余留接口）：
   - `FolderListHome`：排序、列数切换
   - `ContentGridScreen`：视图切换
   - `SecurityScreens`：返回/确认

**单测**（`TooltipMotionTest`）：`quintOut(0)=0`、`(1)=1`、`(0.5)=0.96875`（`1-0.5^5`）、`(0.2)=0.67232`；越界 clamp。

**验收**：长按图标 0.5s 出现气泡，300ms 内 scale 0.8→1.0；气泡不与图标重叠错位；松手立即消失。

**风险**：
- Compose 的 `Popup` 定位在滚动容器内可能偏移，需用 `PopupPositionProvider` 或简单 `Popup(alignment = TopCenter)` 试。
- 长按与现有 `combinedClickable` 的 `onLongClick`（网格项进入多选）冲突 —— 所以**只给纯图标按钮接入**，不给网格项加。
**规模**：M（约 120 行 + 5 条断言）。

---

### P2-3 Ken Burns 幻灯片

**当前差距**

`viewer/ViewerSession.kt:23`：`enum class SlideshowAnimation { None, Slide, Fade }`。文档 §11.1 有「引导 Ken Burns：10s，AccelerateDecelerate，scale 1.0↔1.1，随机 pivot」。

**改动**

1. 枚举加第 4 值：`KenBurns`。默认值不变（`Fade`），不破坏已有设置读取。

2. 纯函数（`viewer/ViewerSettle.kt`）：

```kotlin
const val KEN_BURNS_MS = 10_000

/**
 * Ken Burns 单帧缩放：前半程 1.0→1.1，后半程 1.1→1.0（周期往复）。
 * 用 accelerateDecelerate 平滑两端。
 */
fun kenBurnsScale(t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    val tri = if (p <= 0.5f) p * 2f else (1f - p) * 2f
    return 1f + 0.1f * accelerateDecelerate(tri)
}

/** 以 seed 决定 pivot（0..1 归一化，避免每次重组都变）。 */
fun kenBurnsPivot(seed: Int): Pair<Float, Float> {
    val r = kotlin.random.Random(seed)
    return r.nextFloat() to r.nextFloat()
}
```

3. `ViewerScreen.kt` 幻灯片循环里加分支：`KenBurns` 模式下不换页，而是用 `Animatable` 在 10s 内驱动当前页的 `kenBurnsScale` + pivot 缩放；到 10s 再换页（仍走 P2-1 的 600ms 或直接 scroll）。

4. `SettingsScreen.kt:403-421` 加第 4 个选项。

**单测**：`kenBurnsScale(0)=1`、`(0.5)=1.1`、`(1)=1`、`(0.25)≈1.0854`；`kenBurnsPivot(seed)` 对同 seed 稳定、不同 seed 不同、值域 [0,1)。

**验收**：进入 Ken Burns 模式后画面缓慢推近再拉远，10s 后换页；pivot 每次随机但同一轮内不跳变；触摸屏幕立即停止并回 1.0。

**风险**：
- 与缩放手势冲突：Ken Burns 期间必须禁用 pinch/double-tap，触摸即取消（否则 `Animatable` 与手势抢同一 scale）。
- 性能：每帧改 scale 会重绘，需保证 `graphicsLayer` 驱动而非重组。
- 这是**新增功能**而非对齐既有行为（文档只说「引导」，是引导页的动效），拿来做幻灯片是合理复用，但属于扩展。
**规模**：M（约 100 行 + 6 条断言）。

---

### P2-4 网格内边距 8→16dp

**当前差距**

`ContentGridScreen.kt:694`：`contentPadding = PaddingValues(8.dp)`，`spacedBy(6.dp)`。文档 §13：内边距 16dp（`photos_theme_padding`）。D021 已记录「内边距未对齐，属遗留差距」。

**改动**

`contentPadding = PaddingValues(16.dp)`，间距保持 6dp（间距文档未给单独 token，不动）。

**验收**：网格四周留白翻倍；列数不变（列数由 `columns` 设置决定，不受 padding 影响）；截图对比不出现挤压。

**风险**：纯视觉。窄屏 4 列 + 16dp 边距下每格约窄 4dp，缩略图 16dp 圆角在小格上会更明显（D021 已记此风险）。
**规模**：S（1 行 + 截图）。

---

## 四、批次与顺序

| 批次 | 内容 | 前置 | 规模 | 可单独推送 |
| --- | --- | --- | --- | --- |
| **C1** | P2-1 程序化翻页 | 无 | S | ✅ |
| **C2** | P2-4 网格内边距 | 无 | S | ✅ |
| **C3** | P2-2 PhotosTooltip（纯函数 + 组件 + 3 处接入） | 无 | M | ✅ |
| **C4** | P2-3 Ken Burns | C1（复用翻页） | M | ✅ |

C1 与 C2 互不相关，可并行。C3 独立。C4 放最后，因为它依赖 C1 的翻页路径，且风险最高。

每批固定动作（沿用 A/B 系列惯例）：

1. 纯函数先行 + 单测（JVM，不依赖设备）
2. UI 接线
3. `:next:compileDebugKotlin` + `:next:testDebugUnitTest` 全绿
4. 有决策分歧的写入 `docs/decisions.md`（编号续 D025）
5. 本地提交；推送前确认不含专有资产

---

## 五、需要你拍板的 3 件事

1. **P2-3 是否做？** 它是本阶段唯一「新增功能」而非「对齐既有行为」——文档里的 Ken Burns 属于引导页，我们拿来做幻灯片是扩展。若只想做严格对齐，P2 就只剩 C1/C2/C3。

2. **P2-2 的接入范围？** 建议先接 3 处高频图标按钮。若要全覆盖（`ToolIconButton` 的 8 处全接），会触及安全页与文件夹页，回归面变大。

3. **P2-4 的间距是否一起调？** 只改内边距 8→16、间距保持 6；还是要连间距也放大（文档没给间距 token，放大属于自创）。

---

## 六、与环境限制相关的前置说明

当前**无真机/模拟器**（`adb devices` 为空、无 AVD）。因此：

- 所有可由 JVM 单测覆盖的纯函数逻辑（缓动曲线、pivot 生成）都能验证；
- 时长、缩放、气泡位置的**观感**无法验证，只能靠代码常数与文档对照；
- 每批完成后需标注「待真机核对」项，不虚报为已验证。

这一点与 P1 阶段一致，不因进入 P2 而改变。
