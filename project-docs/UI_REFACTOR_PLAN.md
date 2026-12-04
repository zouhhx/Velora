# Velora UI 视觉与动效重构总纲（双模型审计统一版）

## 0. 全局已确认决策（不可违背）
1. **目标气质**：Apple 式极简克制 + 真实物理流畅感（可打断弹簧、同心圆角、微压感、高可读性）。
2. **自定义字体**：引入 `res/font/` 字体（优先 Inter / Geist / 开源 SF 风格字体，若担心包体可做数字+拉丁子集），重点提升 Hero 车速/计时数字质感。
3. **自绘 M3 控件**：放弃 Material 3 默认 `Switch`、`AlertDialog`、`OutlinedTextField`，在设置页与搜索页改为自绘 Apple 风格组件。
4. **升级 Compose BOM**：在阶段 1 开头将 Compose BOM 从 `2024.06.00` 升级至当前最新稳定版，解锁完整 `animateItem()` 与 `SharedTransitionLayout` 能力。
5. **关键设计裁决**：
   - 仪表盘弹簧：采用 `dampingRatio = 0.90f, stiffness = 110f`（匹配 1Hz GPS 平滑扫动且无过冲；20Hz 加速页用 `stiffness = 220f`），且**必须在 `Canvas` 绘制期读取 `State<Float>.value`**，禁止在组合期解包引发重组。
   - 悬浮材质：**禁止无模糊的“假玻璃”半透明**；地图浮层采用高不透明 `surface`（96%–100%）+ `0.5.dp` 主题自适应 Hairline 描边 + 极克制环境阴影（`ambient/spot alpha ≤ 10%`）。
   - 同心圆角比例：设置页卡片遵循 `外卡 20dp -> padding 10dp -> 分段槽 10dp -> padding 3dp -> 滑块 7dp`；导航底栏 `EtaStrip` 遵循 `外卡 24dp -> padding 10dp -> 按钮 14dp`。
   - 严重超速预警：优先采用“进入时单次冲击弹簧脉冲 + 常亮高亮”或极轻正弦呼吸，**严禁 `LinearEasing`**，且主圆弧、数字、徽章表现必须同步。
6. **近期新增 UI 保护与纳入说明（2026-12-04 同步）**：
   - **保护 `NavHud.kt` 新版矢量（影响阶段 3 / S3-5）**：`NavHud.kt` 已重绘主转向箭头与组合车道矢量（含 90° 圆角直角分叉与优化后的杆身比例）。合并巡航与导航两套 `LaneGuide` 时，**必须以最新 `NavHud.kt` 的矢量绘制逻辑为基准抽离复用**（仅补充 `drawWithCache` 缓存与统一卡片容器/描边样式），严禁覆盖回退旧箭头。
   - **纳入设置页新增语音配置（影响阶段 4 / S4-1）**：`SettingsScreen.kt` 新增了「导航语音播报」二级平滑展开项（播报来源 2 项 / 百度原生 4 档位 / MiMo 5 音色）。改造 `Segment` 滑块与行内边距时，需将这三组新控件一并纳入：统一接入 `Motion.kt` 弹簧展开、检查 4 选项与 5 选项在 360dp 窄屏下是否挤压折行，并确保不破坏其与 `SettingsRepository` / `VoiceConfig` 的绑定。
---

## 1. 强制执行协议（任何执行模型必须遵守）
每个阶段必须严格分为 **Step A（源码核验）→ Step B（代码实施）→ Step C（自检与交接）**：

* **Step A（严禁跳过）**：逐条打开本阶段列出的文件，核验该问题在**当前最新源码**中是否真实存在、是否存在未预见的底层约束（如百度地图 GL 生命周期）。输出核验表，每条标记为 `[CONFIRMED]` / `[PARTIAL]` / `[FALSE_POSITIVE]` / `[CONSTRAINT]` 并附简短代码依据。
* **Step B**：仅修改 `CONFIRMED` / `PARTIAL` / 安全方案后的 `CONSTRAINT` 项；对 `FALSE_POSITIVE` 绝对不做多余改动。**严禁破坏现有业务逻辑、定位/导航核心状态机及百度 SDK 稳定性。**
* **Step C**：执行 Gradle 编译检查（`assembleDebug` 或对应任务），确认零编译错误；并在本文档底部“阶段交接日志”中记录本阶段新增/修改的关键符号、Token 名与跳过项，供下一阶段模型读取。

---

## 阶段 0：安全红线、数据正确性与高危 Bug 止血（零设计系统依赖）
> 目标：独立修复不影响视觉体系的安全、兼容性与功能硬伤，快速合并。

| ID | 来源 | 待核验位置 | 待核验问题描述 | 目标修复方向 |
| :--- | :--- | :--- | :--- | :--- |
| **S0-1** | `[M4独发现]` | `MapScreen.kt`, `MapBackdrop.kt` | 静态地图加载失败时静默回退到 `MapBackdrop`，绘制了写着 `"120"` / `"100"` 的伪造限速牌和假电子眼，存在行车安全隐患 | 立即移除 `MapBackdrop` 中的假限速牌与假电子眼（仅保留纯几何底纹或克制空态），补充失败日志区分无网/AK异常 |
| **S0-2** | `[M4独发现]` | `LimitSign.kt` | `limit == 0` 时 `visible = limit != null` 仍为 true，会渲染出写着 `"0"` 的限速牌 | 收紧条件为 `limit != null && limit > 0`，`lastLimit` 仅缓存正整数 |
| **S0-3** | `[M4独发现]` | `NavHud.kt`, `Enums.kt` | `CameraType.OTHER`（闯红灯/违停等）落入 `else -> "测速"` 分支被误标为测速摄像头 | 补全枚举映射，未知/其他类型统一兜底为 `"电子眼"` |
| **S0-4** | `[M4独发现]` | `NavSearchScreen.kt` | 路线 Tab 使用整数除法 `${tab.lengthM / 1000}公里`，小于 1km 会显示 `"0公里"` | 复用 `formatNavEtaDistance` / `formatNavEtaDuration` 或保留一位小数 |
| **S0-5** | `[M4独发现]` | `MapScreen.kt`, `build.gradle` | `minSdk 26` 但 `MapEdgeBlur` 无条件调用 `Modifier.blur`（需 API 31+），Android 8–11 上会静默退化为两张清晰地图硬边叠加 | 增加 `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` 判断，旧系统走纯 `DstOut` 渐变融入降级分支 |
| **S0-6** | `[共识]` | `NavSearchScreen.kt` | 根布局缺少 `navigationBarsPadding()` 和 `imePadding()`，软键盘弹起遮挡“开始导航”；输入框缺 `imeAction = Search` | 补齐 insets 与 `KeyboardOptions`/`KeyboardActions`（点击搜索收起键盘并触发搜索） |
| **S0-7** | `[Neon独发现]` | `NavSearchScreen.kt` | UI 顶部直接暴露内部调试文案（如 `"算路成功 700点 · 3条"`） | 移除面向用户的工程调试信息，仅保留必要用户态提示 |
| **S0-8** | `[M4独发现]` | `AccelScreen.kt`, `AccelViewModel.kt`, `AccelActivity.kt` | 运行中按钮文案叫“结束”却调用 `cancel()` 丢弃成绩；`AccelActivity` 无视用户 `keepScreenOn` 设置强制常亮；跨线程 `var` 缺 `@Volatile` | 核实业务意图（改文案为“取消”或真正保存）；接入 `keepScreenOn` 监听；跨线程变量加 `@Volatile` 或转 `StateFlow` |
| **S0-9** | `[M4独发现]` | `CruiseScreen.kt` | `pendingStart` 与 `showSearch` 定义在 `AnimatedVisibility` 内部的 `MapChromeHost` 中，320ms 启动窗口内收起地图会导致导航启动令牌丢失 | 将 `pendingStart`、`startGate`、`showSearch` 状态提升至 `CruiseScreen` 作用域 |

---

## 阶段 1：底层升级与 Design Tokens 地基（BOM + 字体 + 动效/材质/排版基元）
> 目标：建立全站唯一设计真源，不改复杂页面布局，确保升级与 Token 编译通过。

| ID | 来源 | 待核验位置 | 待核验问题描述 | 目标修复方向 |
| :--- | :--- | :--- | :--- | :--- |
| **S1-1** | `[已决策]` | `gradle/libs.versions.toml` / `build.gradle` | Compose BOM 停留在 `2024.06.00`（Compose 1.6） | 升级至最新稳定版 Compose BOM，修复潜在废弃 API 警告并验证编译通过 |
| **S1-2** | `[共识+决策]` | `res/font/`, `ui/theme/Type.kt` | `Type.kt` 为空 `Typography()`，全站散落 17–18 种魔法字号、存在 `<11sp` 蚁文，实时数字缺 `tnum` | 引入自定义字体（含 Regular/Medium/SemiBold/ExtraLight）；在 `Type.kt` 定义 7–8 档语义 `SlmTypography`（全带明确 `lineHeight`、`includeFontPadding = false`、数字统一 `tnum`、Hero 负字距 `-0.04em`、最小字号 `≥11sp`） |
| **S1-3** | `[共识]` | 新建 `ui/theme/Motion.kt` | 全库 0 处 `spring()`、56 处 `tween()`，`SlmEase` 在 5 个文件复制粘贴，无无障碍减动效支持 | 建唯一动效真源：`GaugeSpring(0.90, 110)`、`AccelGaugeSpring(0.90, 220)`、`InteractiveSpring(0.88, 420)`、`SnappySpring(0.82, 620)`、`PressSpring(0.70, 900)`、`FadeIn(200)`/`FadeOut(140)` 及 `rememberReducedMotion()` |
| **S1-4** | `[共识]` | `ui/theme/Motion.kt` 或 `Modifier` 工具 | 全库 0 处物理按压反馈，裸用 Material 默认灰色 Ripple | 封装 `Modifier.slmPressable(pressedScale = 0.965f, pressedAlpha = 0.86f, haptic = true)`（禁用默认 Ripple + `PressSpring` + 轻触觉） |
| **S1-5** | `[共识]` | `ui/theme/Color.kt`, `Shape.kt`, `Space.kt`, `Theme.kt` | 20 种散落 alpha、21/23 处描边不区分深浅模式、亮色 `dim` 对比度仅 1.9:1、全站 0 阴影、无圆角/间距/触控尺寸 Token、主题切换硬切 | 1) `Color.kt` 增补明暗分离的 `hairline`/`hairlineStrong`、`mintDim`/`redDim`/`amberDim`/`greenDim`，拉高 `dim` 至 `≥3:1`（同时将 `mint` 重命名或补充语义别名）；2) `Shape.kt` 定义 `SlmRadius` 与 `concentric(inner, gap)`；3) `Space.kt` 定义 `rowV = 13.dp`、`touchMin = 44.dp`；4) 封装 `Modifier.slmFloatingCard(shape)`（纯色/高不透明 + `0.5.dp` hairline + 极轻环境阴影）；5) `Theme.kt` 对核心色加 `animateColorAsState(tween(240))` |
| **S1-6** | `[共识]` | `res/values/themes.xml`, `values-night/themes.xml`, `SlmTopBar.kt` | `windowBackground` 硬编码纯黑致浅色模式冷启动黑闪；设置/加速/搜索三页顶栏规格完全不统一 | 改 `windowBackground` 为 `@color/ic_launcher_bg`（补齐双份主题）；抽离全站唯一 `SlmTopBar`（44dp 圆形/热区返回按钮、16dp 水平边距、17sp SemiBold 标题） |

---

## 阶段 2：巡航主视觉与 120fps 渲染管线重塑
> 目标：把用户 90% 时间盯着看的主仪表盘、地图展开转场与胶囊动效打磨到 Apple 级流畅度。

| ID | 来源 | 待核验位置 | 待核验问题描述 | 目标修复方向 |
| :--- | :--- | :--- | :--- | :--- |
| **S2-1** | `[共识]` | `SpeedGauge.kt`, `IntervalAvgCircle.kt` | 进度弧裸接 1Hz 车速硬跳；超速变色单帧硬切；“KM/H” 缺字距居中补偿且用低对比 `dim` 色；两环底轨色阶不一 | 1) 用 `GaugeSpring` 平滑 `frac` 并在 `Canvas` 内读 `State.value`；2) 用 `animateFloatAsState` + `lerp` 平滑染红；3) 补齐 `tnum`、负字距、`lineHeight = 0.95em`、“KM/H” 光学居中补偿及 `muted` 色；4) 统一两环底轨为 `colors.gaugeTrack`、`IntervalAvgCircle` 标签钳制 `≥11sp` |
| **S2-2** | `[共识]` | `SpeedGauge.kt`, `StatusBadge.kt`, `IntervalAvgCircle.kt` | `rememberSevereBlinkAlpha` 用 `LinearEasing` 且在组合期解包导致 120Hz 全树重组；主圆弧不随动；`StatusBadge` OVER→SEVERE 硬切且组合期写 `lastState` | 改为返回 `State<Float>` 仅在 `graphicsLayer`/`Canvas` 读取（0 重组）；改用单次弹簧脉冲或正弦 `FastOutSlowIn` 呼吸（支持 `reducedMotion`）；主圆弧同步参与；`StatusBadge` 用 `animateColorAsState` + `animateContentSize` + `AnimatedContent` 平滑过渡，消除组合期写状态 |
| **S2-3** | `[Neon独发现]` | `CruiseScreen.kt` | `showSpeed == false`（冷启动/地库搜星）时隐藏整个仪表，主屏一片空白像卡死 | 无速度时渲染极低对比度的静默仪表底轨 + 克制 `—` 呼吸占位，搜到星后原位平滑点亮 |
| **S2-4** | `[共识]` | `CruiseScreen.kt`, `MapScreen.kt`, `TrafficLightCapsule.kt` | 地图展开/收起用 620ms `tween` + 盲猜 `delay(640)`/`delay(560)` 同步（快点打断状态错乱）；3 处 `while(true){delay}` 轮询 `StateFlow` | 切换为可打断 `InteractiveSpring`，用 `animateTo` 返回的 `AnimationResult` 驱动 `mapSettled`/`recenterKey` 和速度冻结；3 处轮询全改 `Flow.map{}.distinctUntilChanged().collectAsStateWithLifecycle()` |
| **S2-5** | `[共识]` | `CruiseScreen.kt`, `MapScreen.kt` | 地图全屏展开后 `MapTransitionLayer` 仍每帧跑 `Offscreen` FBO；`MapEdgeBlur` 双层模糊叠加且 alpha 曲线错误、每帧新建 `Brush`；角落热区有矩形 Ripple 且比设计稿上移 44dp | 仅在 `progress.value < 0.999f` 启用 `Offscreen` 与 `DstOut`；合并为单层模糊或离线烘焙单张 1/4 分辨率模糊渐隐图 + `drawWithCache`；角落热区关默认 Ripple（按下微缩 `0.985f`），对齐状态栏安全偏移 |
| **S2-6** | `[共识]` | `CruiseScreen.kt`, `MapBackdrop.kt` | `CruiseContent` 硬编码 `topPad = 54.dp` / `bottomPad = 30.dp`，三键导航栏裁切胶囊；横屏 `MapBackdrop` 过度放大 2x 且描边外溢 | 接入 `WindowInsets.safeDrawing` / `statusBarsPadding()` / `navigationBarsPadding()`；修复横屏缩放策略与描边内缩对齐 |
| **S2-7** | `[共识]` | `CruiseScreen.kt`, `CameraCapsule.kt`, `TrafficLightCapsule.kt`, `LaneGuide.kt` | 3 处 `Spacer(Modifier.width(animatedDp))` 逐帧重排；胶囊叠加 `slideInVertically` + `expandVertically` 导致裁剪撕裂；竖屏区间环入场致主表盘突缩跳位；进出时长对称且方向无语义 | 清除 `Spacer` 动态宽度改用常量间距/合成层；去掉子项 `expandVertically` 改父容器 `animateContentSize(SnappySpring)`；按空间归属分配方向（上落/下升），退场时长为入场 60–70%；竖屏 `portraitGauge` 加 `animateDpAsState(InteractiveSpring)` |

---

## 阶段 3：导航链路空间连续性与高频浮层光学精修
> 目标：彻底消除搜索→选路→导航链路的闪烁、破版、重叠与“工程测试页”观感。

| ID | 来源 | 待核验位置 | 待核验问题描述 | 目标修复方向 |
| :--- | :--- | :--- | :--- | :--- |
| **S3-1** | `[Neon独发现]` | `CruiseScreen.kt`, `NavStartWindow.kt`, `NavSearchScreen.kt` | 点“开始导航”后搜索页立即消失，但 `NavStartWindow` 等待 320ms 才启动，期间屏幕闪回 `MapChrome` 再闪进 `NavHud`；搜索页/预览页/导航 HUD 全部一帧硬切 | **先核验 320ms 是否为百度双地图防崩溃硬约束**；在 `pendingStart != 0` 期间保持遮罩或抑制 `MapChrome` 露出；为 `NavSearchScreen`、列表→预览、`MapChrome`↔`NavHud` 补齐空间一致的 `AnimatedVisibility` / `AnimatedContent` 过渡 |
| **S3-2** | `[共识]` | `NavSearchScreen.kt` | 裸 Material `OutlinedTextField`；18dp 裸字 `"返回"`；路线卡片 `"27公里 · 68分\n钟"` 孤字折行；“开始导航”禁用态与可用态视觉相同；列表缺 `key` 与 `animateItem()`；5 条路径竞争写入单个 `status` 字符串；地址行对比度过低 | 1) 换自绘 Apple 填充搜索框（带搜索图标 + 清除 `×`）+ `SlmTopBar` 返回；2) 路线卡改大号主时间（单行不折）+ 次行距离/红绿灯；3) 禁用态压暗 + 算路文案；4) `items(..., key = ...)` + `Modifier.animateItem()`；5) `status` 改密封类分优先级；6) 地址行升至 `muted` + `12sp` + `Ellipsis` |
| **S3-3** | `[Neon独发现]` | `MapScreen.kt` | `MapChrome` 顶栏三控件高度/圆角不统一（42dp/自适应/13dp/13.44dp），且与 `TrafficLightCapsule` 同占 `top = 14.dp`，窄屏物理重叠 | 顶栏三控件统一 `44dp` 高度与统一圆形/胶囊语汇；`TrafficLightCapsule` 下移至顶栏下方独立行彻底防碰撞 |
| **S3-4** | `[共识]` | `NavHud.kt`, `TrafficLightCapsule.kt`, `MapScreen.kt` | `EtaStrip` 外圆角 `18dp` 内按钮 `999dp` 圆角倒挂、粗 `1.5dp` 灰边、切 `"取消总览"` 挤扁窄屏；`TrafficLightCapsule` 多行用 `999dp` 畸变成椭球且仅靠圆点颜色区分红绿灯；`MapChrome` 浮窗圆角不同心 | 1) `EtaStrip` 改外 `24dp` + 内边距 `10dp` + 按钮 `14dp`、去粗边换柔和填充、按钮改对称两字 `"总览"/"跟随"` + `"退出"`；2) `TrafficLightCapsule` 单行 `CircleShape` / 多行 `20dp` + `animateContentSize`，补充文字状态（红/绿/黄）兼顾色觉障碍；3) 所有浮窗统一套用 `slmFloatingCard` 与 `slmPressable` |
| **S3-5** | `[共识]` | `LaneGuide.kt`, `NavHud.kt` | 巡航与导航存在两套分裂的车道组件（圆角/描边/间距/箭头实心空心全不同），`NavLaneGuide` 用 `1.5dp` 粗边，`LaneGuide` 缺推荐高亮与 `horizontalScroll`，`Canvas` 每帧 `new Path()`，`EMPTY` 车道渲染为空白格 | 合并为唯一 `LaneGuide`（`12dp` 圆角、`0.5dp` 边、推荐车道用 `mintDim` 底色 + `mint` 图标、`horizontalScroll`、`drawWithCache` 缓存 `Path`、统一 2dp Round Cap 线性图标，`EMPTY` 不画边框） |
| **S3-6** | `[M4独发现]` | `MapScreen.kt` (`MapLegend`) | 图例里的限速牌画成了 `3dp` 圆角小方块，与实际圆形限速牌不符 | 改为 `CircleShape` 或直接复用 `MiniLimitSign(size = 14.dp)` |

---

## 阶段 4：设置页、加速页与全局边界态收口
> 目标：消除最后一片 Material 割裂感，补齐触控可达性、状态恢复、无障碍与极致微交互。

| ID | 来源 | 待核验位置 | 待核验问题描述 | 目标修复方向 |
| :--- | :--- | :--- | :--- | :--- |
| **S4-1** | `[共识+决策]` | `SettingsScreen.kt` | 裸用 M3 `Switch` 与 `AlertDialog`；`Segment` 是蓝框按钮组且零动画；卡片与内部控件圆角不同心；5 套行内边距 + 3 条左对齐轴；行内按钮触控高仅 `28dp`；使用系统 `Toast` 且剪贴板空指针仍报成功 | 1) 自绘 Apple `SlmSwitch`（46×27dp、弹簧拇指 + 轻阴影）与圆角轻材质弹窗；2) 重写 `Segment` 为同心轨道+弹簧滑块（外卡 `20dp`→槽 `10dp`→滑块 `7dp`）；3) 统一行垂直内边距 `13dp`、统一 `16dp` 左对齐轴、行内按钮触摸区扩至 `44dp`；4) `Toast` 改为顶部/行内微胶囊反馈，复制前校验 `clipboard != null` |
| **S4-2** | `[共识]` | `AccelScreen.kt`, `AccelViewModel.kt` | `AccelGauge` 用 `dp.value.sp` 随系统大字撑破表盘；`9sp`/`9.5sp` 不可读字号；`AssistPill` 高 24dp 且文案过长挤顶栏；`ScoreStrip` 用 `999dp` 臃肿；20Hz 状态更新无去重且丢弃 `reason`/`qualityText` | 1) `AccelGauge` 改 `LocalDensity.current.toSp()` 锁定缩放 + `AccelGaugeSpring`；2) 最低字号提至 `11sp`、`AssistPill` 精简文案并扩触控至 `44dp`、`ScoreStrip` 改 `20dp` 圆角；3) 拆分计时器流或加 `distinctUntilChanged()`，在 `StatusLine` 渲染 `reason`/`qualityText` |
| **S4-3** | `[共识]` | `LimitSign.kt` | `MiniLimitSign` 圆形元素用 `expandHorizontally` 横向拉伸；环宽常数未按尺寸插值；限速值切换无过渡；白底无阴影显贴纸感 | 入场改 `scaleIn(SnappySpring, 0.65f)`、退场快速 `fadeOut`；环宽改尺寸插值公式；限速值变化加 `AnimatedContent` 轻幅上下翻牌 + 一次轻脉冲；加 `1dp` 极轻阴影 |
| **S4-4** | `[M4独发现]` | `AndroidManifest.xml`, `MainActivity.kt`, `SettingsActivity.kt`, `SettingsScreen.kt`, 全站 `Canvas`/`Text` | `configChanges` 漏 `density/fontScale/locale` 致改字号丢搜索与密钥输入；权限拒绝永久空屏；服务过期/配额用尽只给一个琥珀点；全站仅 2 处 `contentDescription`；36 处 `Text` 缺溢出保护；`SettingsActivity` 默认生硬转场 | 1) 补全 `configChanges` + 关键输入改 `rememberSaveable` + `SimpleDateFormat` 绑 `Locale` key；2) 权限拒绝增加克制引导卡片、服务状态行展示具体失败原因与建议动作；3) 为核心 `Canvas` 图标与按钮补齐 `semantics`/`contentDescription`/`Role.Button`；4) 补全动态 `Text` 的 `maxLines` + `Ellipsis`；5) 优化设置页进入/退出转场（自定义平滑动画或 `SharedTransitionLayout`） |

---

## 阶段交接日志（每完成一阶段由执行模型追加）
- **阶段 0**（2026-12-04 已完成；`assembleDebug` + `testDebugUnitTest` 全部通过，零编译错误与回归）：
  - **已落地修复**：
    - `S0-1`：`MapBackdrop.kt` 移除虚构 `"120"`/`"100"` 限速牌、假测速眼与 `mapSign`；`MapScreen.kt` 静态图降级加载增加分场景失败日志（`no_network` / `timeout` / `http_error` / `ak_or_decode_error`），`MapLegend` 移除与底纹不符的假电子眼/限速牌图例。
    - `S0-2`：`LimitSign.kt`（`LimitSign` / `MiniLimitSign`）、`CameraCapsule.kt`、`MapScreen.kt`（`MapChrome`）统一收紧有效限速条件为 `limit != null && limit > 0`，`lastLimit` 仅缓存正整数。
    - `S0-3`：`NavHud.kt` 补全 `CameraType` 四分支穷举映射，`CameraType.OTHER` 兜底显示 `"电子眼"`（无需改 `Enums.kt`）。
    - `S0-4`：`NavSearchScreen.kt` 路线卡片直接复用同包 `NavHud.kt` 的 `formatNavEtaDistance` 与 `formatNavEtaDuration`。
    - `S0-5`：`MapScreen.kt` 为 `MapEdgeBlur` 与 `edgeReady` 增补 `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` 守卫，API 26–30 仅保留外层 `DstOut` 渐隐。
    - `S0-6`：`NavSearchScreen.kt` 补齐 `.navigationBarsPadding().imePadding()`，输入框增补 `ImeAction.Search` 与 `submitSearch()`（收起键盘并即时搜索，取消过时防抖写回）。
    - `S0-7`：`NavSearchScreen.kt` 移除顶部工程 `navStatus` 裸输出，修正算路成功清零 `status`，仅将真实失败态映射为用户可读中文提示。
    - `S0-8`（部分实施）：`AccelScreen.kt` 运行态主按钮改 `"取消测试"`（附单行防折行），`AccelActivity.kt` 改订阅 `settingsRepo.settings.keepScreenOn` 动态控制常亮。
    - `S0-9`：`CruiseScreen.kt` 将 `showSearch`、`startGate`、`pendingStart`、`NavStartWindowEffect` 提升至 `CruiseScreen` 顶层，新增 `collapseMap()` 在收起地图时同步清理 `showSearch` 并严格保留 `live == false -> onCancel()`（`VA-F01`）契约。
  - **跳过项与约束提示（供后续阶段参考）**：
    - `S0-8c`（`AccelViewModel` 跨线程 `@Volatile`）：核验为 `FALSE_POSITIVE`（所有 `var` 严格主线程封闭，`AccelAssistSensor` 绑定主线程 `Handler`，`storeExecutor` 仅访问不可变 `val` 并切回 `Dispatchers.Main.immediate`），未改动 `AccelViewModel.kt`。
    - `S0-9` 约束提醒：阶段 3 做 `S3-1` 时，`showSearch` / `pendingStart` 已在 `CruiseScreen` 顶层可用，且严禁破坏 `live == false -> onCancel()` 的 `NavStartWindowTest` 契约。
- **阶段 1**（2026-12-04 已完成；`assembleDebug` + `testDebugUnitTest` + `compileDebugAndroidTestKotlin` 全部通过，零错误、零回归）：
  - **Compose BOM（`S1-1`）**：`app/build.gradle`（`implementation` 与 `androidTestImplementation` 两处）由 `2024.06.00` 升级至 `androidx.compose:compose-bom:2025.12.00`（Compose `1.10.0` / Material3 `1.4.0`，完整支持正式版 `Modifier.animateItem()` 与 `SharedTransitionLayout`）。*注：`2026.12.00` 因 `ui 1.13.1` 硬性要求 `compileSdk 37` + `AGP 9.1.0`（当前为 `compileSdk 36` + `AGP 8.13.2`）已按预案自动回落至 `2025.12.00`。*
  - **字体与排版 Token（`S1-2`）**：
    - `res/font/` 新增 Inter Latin+数字 6 字重（SIL OFL 1.1，总计 ~393 KB，均验证含 `tnum`）：`inter_extralight.ttf`、`inter_light.ttf`、`inter_regular.ttf`、`inter_medium.ttf`、`inter_semibold.ttf`、`inter_bold.ttf`。
    - `ui/theme/Type.kt` 导出：`SlmFontFamily`、`SlmTypography`（8 档：`displayLarge 40sp` / `headlineMedium 22sp` / `titleMedium 17sp` / `bodyLarge 15sp` / `bodyMedium 14sp` / `labelLarge 13sp` / `bodySmall 12sp` / `labelSmall 11sp`，统一 `includeFontPadding = false`）、`SlmTypeTokens.tabular`、`SlmTypeTokens.heroNumber(fontSize: TextUnit, fontWeight: FontWeight = FontWeight.Light): TextStyle`（`-0.04em` / `0.95em` 行高 / `tnum`）。
  - **物理动效与微压感基元（`S1-3`、`S1-4`）**：
    - `ui/theme/Motion.kt` 导出：`SlmMotion.GaugeSpring(0.90f, 110f)`、`SlmMotion.AccelGaugeSpring(0.90f, 220f)`、`SlmMotion.InteractiveSpring(0.88f, 420f)`、`SlmMotion.SnappySpring(0.82f, 620f)`、`SlmMotion.PressSpring(0.70f, 900f)`、`SlmMotion.interactiveSpring<T>(visibilityThreshold)`、`SlmMotion.snappySpring<T>(visibilityThreshold)`、`SlmMotion.FadeInSpec(200ms)`、`SlmMotion.FadeOutSpec(140ms)`、`SlmMotion.ThemeColorSpec(240ms)`、`SlmMotion.SineBreathEasing`、`SlmMotion.motionOrSnap(reducedMotion, spec)`。
    - `rememberReducedMotion(): Boolean`（动态监听系统 `ANIMATOR_DURATION_SCALE == 0`）。
    - `@Composable fun Modifier.slmPressable(enabled = true, pressedScale = 0.965f, pressedAlpha = 0.86f, haptic = true, role: Role? = Role.Button, onClickLabel: String? = null, onClick: () -> Unit): Modifier`（关闭 Ripple、绘制期读写 `graphicsLayer` 零重组、`CLOCK_TICK` 触觉反馈）。
  - **色彩、圆角、间距与悬浮材质 Token（`S1-5`）**：
    - `ui/theme/Color.kt`：`SlmColors` 标 `@Immutable`；保留 `mint` 并新增 `accent`/`accentDim` 别名；拉高 `dim` 对比度（亮 `#84848A` ≥3.3:1 / 暗 `#7C7C80` ≥4.0:1）；新增明暗分离 `hairline`、`hairlineStrong`、`mintDim`、`redDim`、`amberDim`、`greenDim`。
    - `ui/theme/Theme.kt`：`LocalSlmColors` 改为 `compositionLocalOf`，`SpeedLimitMeterTheme` 对核心主题色采用 `animateColorAsState`（减动效模式下 `snap()`），M3 `outline` 改用 `slm.hairlineStrong`。
    - `ui/theme/Shape.kt` 导出：`SlmRadius`（`xs=7dp` / `sm=10dp` / `md=14dp` / `lg=20dp` / `card=24dp` / `pill=999dp` / `concentric(inner, gap)` / `concentricShape(inner, gap)`）、`SlmShapes`、`@Composable fun Modifier.slmFloatingCard(shape = SlmShapes.lg, strongBorder = false, surfaceAlpha = 0.98f, elevation = 10.dp): Modifier`（高不透明 96%–100% 实底 + `0.5dp` hairline + `alpha ≤ 10%` 阴影）。
    - `ui/theme/Space.kt` 导出：`SlmSpace`（`xxs=3dp` / `xs=6dp` / `sm=10dp` / `md=14dp` / `screenH=16dp` / `rowV=13dp` / `sectionGap=20dp` / `touchMin=44dp`）。
  - **防黑闪主题与统一顶栏（`S1-6`）**：
    - `res/values/themes.xml`（`@color/ic_launcher_bg` + `windowLightStatusBar=true`）与新建 `res/values-night/themes.xml`（`@color/ic_launcher_bg` + `windowLightStatusBar=false`）。
    - `ui/component/SlmTopBar.kt` 导出：`@Composable fun SlmBackButton(onClick: () -> Unit, modifier: Modifier = Modifier, contentDescription: String = "返回")` 与 `@Composable fun SlmTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {})`。
  - **后续阶段提示**：Compose `1.10.0` 已对 `Path.quadraticBezierTo` 发出废弃提示（建议 `quadraticTo`），阶段 2/3 改造 `MapBackdrop`、`LaneGuide`、`NavHud` 时可顺手替换消除警告。
- **阶段 2**（2026-12-04 已完成；`assembleDebug` + `testDebugUnitTest` + `compileDebugAndroidTestKotlin` 全部通过，已导出 `dist/Velora-preview-debug.apk`）：
  - **双表盘物理动效与 0 重组预警（`S2-1`、`S2-2`、`S2-3`）**：
    - `SpeedGauge.kt`：新增 `hasSpeed: Boolean = true` 支持无星搜星静默底轨 + 轻呼吸 `"—"` / `"定位中"` 占位（消灭冷启动/地库白屏死等）；进度弧接 `SlmMotion.GaugeSpring` 且在 `Canvas` 绘制期读 `State<Float>.value`；超速染红用 `lerp` 平滑渐变；主数字接 `SlmTypeTokens.heroNumber`（`Inter + tnum + -0.04em + 0.95em`），`"KM/H"` 改 `colors.muted` 并补 `start = 1.5.dp` 光学居中；原 `rememberSevereBlinkAlpha` 重构为 `internal fun rememberSeverePulseAlpha(active: Boolean, label: String): State<Float>`（`SineBreathEasing` 900ms 轻呼吸 + `reducedMotion` 常亮 + 0 重组同步驱动主圆弧/数字/徽章，并叠加进入 `SEVERE` 时的单次 `1.035f` 冲击弹簧微弹）。
    - `IntervalAvgCircle.kt`：进度弧接 `GaugeSpring`、超速平滑 `lerp`、底轨统一 `colors.gaugeTrack`、标签字号钳制 `≥11.sp`、接入 `heroNumber` 与 0 重组 `rememberSeverePulseAlpha`。
    - `StatusBadge.kt`：新增可选 `pulseAlpha: State<Float>? = null` 与主表盘完全同频；消除组合期写 `lastState`（改 `SideEffect`）；`OVER ↔ SEVERE` 用 `animateColorAsState` + `colors.redDim` + `animateContentSize(snappySpring)` + `AnimatedContent` 平滑过渡，最小字号升至 `11.sp`。
  - **地图可打断弹簧、Flow 替换轮询与 120fps 渲染管线（`S2-4`、`S2-5`）**：
    - `CruiseScreen.kt`：`mapProgress` 改可打断 `SlmMotion.InteractiveSpring`，用 `AnimationEndReason.Finished` 替代 `delay(640)` / `delay(560)` 驱动 `mapSettled` 与收起归中；`MapLayerHost` 与 `MapChromeHost` 移除 `while(true){delay}` 改为 `Flow.map{}.distinctUntilChanged().collectAsStateWithLifecycle()`（展开中通过 `settled` 冻结文本快照）；`MapTransitionLayer` 在 `progress >= 0.999f` 释放 `CompositingStrategy.Offscreen` FBO 并用 `drawWithCache` 缓存渐变 `Brush`；角落地图热区关默认 Ripple、补 `statusBarsPadding()`、按下以 `PressSpring` 驱动小地图微缩 `0.985f` + `CLOCK_TICK` 触觉。
    - `MapScreen.kt`：`MAP_ZOOM_ANIM_MS` 由 `620` 对齐至 `380` 匹配弹簧收敛；`MapEdgeBlur` 合并为单层 1/4 分辨率模糊 + 预计算静态 `64×64` 联合蒙版 `MapEdgeUnionMask` + 二次曲线衰减（零每帧 `Brush` 分配、GPU 模糊减半）。
    - `TrafficLightCapsule.kt`：保留本地墙钟倒计时但跳过 `>300m` 不可见协程并按 `LightRow` 相等去重（重组降至 ≤1 次/秒）；黄闪改为 0 重组 `rememberFlashingAlphaState` + `graphicsLayer`；新增可选 `fromTop: Boolean = false`（`MapChrome` 传入 `true`）。
  - **安全区适配与胶囊平滑让位（`S2-6`、`S2-7`）**：
    - `CruiseScreen.kt`：`CruiseContent` 接入 `WindowInsets.safeDrawing`；竖屏 `portraitGauge` 接 `animateDpAsState(interactiveSpring)`；横屏/竖屏表盘容器与底部胶囊栈均挂 `animateContentSize`；消除 `avgGap`/`leadingGap`/`floatGap` 全部 3 处 `Spacer(Modifier.width(animatedDp))`。
    - `MapBackdrop.kt`：修复横屏 2x 过放大与描边溢出（`clipRect` + `drawWithCache` 路径缓存），并将 `quadraticBezierTo` 替换为 `quadraticTo`。
    - `CruiseScreen.kt` / `CameraCapsule.kt` / `TrafficLightCapsule.kt` / `LaneGuide.kt`：清除全部 4 处重复 `SlmEase`，胶囊统一去掉子项 `expandVertically`/`shrinkVertically`，改为短促不对称弹簧入退场（入场 `FadeInSpec + SnappySpring` 方向位移，退场 `FadeOutSpec + 140ms scaleOut`）。
  - **阶段 2 实机补充精修（2026-12-04）**：
    - 地图缩略图重影与快切偏移根治（方案 A）：`MapScreen.kt` 严格限定仅首页静止态（`!detail && !navActive && !preview`）截取模糊快照；`onMapStatusChangeStart` 与切换 `detail` 立即递增 `snapshotGeneration` 并使旧快照失活（过渡期零毫秒重影，由外层 `DstOut` 羽化兜底）；收起地图合并为单次原子动画 `newLatLngZoom(target, HOME_MAP_ZOOM, 380ms)`（无有效定位时降级 `zoomTo(HOME_MAP_ZOOM, 380ms)`，并附带 `380+60ms` 兜底抓图防 SDK 零位移不回调）；落稳后 `60ms` 抓新快照并以 `180ms` 平滑淡入（减动效态 `snap()`）；`CruiseScreen.kt` 移除收起后的第二段 `recenterKey`，全屏右下角手动定位按钮归中功能完整保留。
    - `SpeedGauge.kt` 无定位占位精简：删除 `"定位中"` 文字，保留原占位高度、静默浅灰圆环与 `"—"` 呼吸动画、`"KM/H"` 及定位成功后的平滑过渡。
  - **阶段 3 交接提示**：`TrafficLightCapsule` 已支持 `fromTop` 与 `tnum`；`LaneGuide` 仅改了入退场动效，阶段 3 做 `S3-5` 合并时需按全局决策 0.6 以 `NavHud.kt` 新版矢量为准。
- **阶段 3**（2026-12-04 已完成；`assembleDebug` + `testDebugUnitTest` + `compileDebugAndroidTestKotlin` 全部通过，已导出 `dist/Velora-preview-debug.apk`）：
  - **导航状态机无缝过渡与双地图安全窗口保护（`S3-1`）**：
    - `CruiseScreen.kt`：透传 `startingNav = pendingStart != 0` 至 `MapChromeHost`，全屏地图悬浮层改 `AnimatedVisibility(visible = !navActive && !startingNav)` 消除点击"开始导航"后 320ms 退回全屏地图的闪烁；`startingNav && !navActive` 期间叠加居中 `slmFloatingCard(SlmShapes.pill)` 深色过渡胶囊（"正在进入导航…"）；`NavHud` 与 `NavSearchScreen` 均包 `AnimatedVisibility`，其中 `NavSearchScreen` 在 `startingNav == true` 时强制 `ExitTransition.None` 立即卸载预览地图，100% 保留 `NavStartWindow.kt` 320ms 百度双 `TextureMapView` 安全销毁窗口与 `NavStartWindowTest` 契约，且不触碰阶段 2 的地图缩略图方案 A 与单次 `newLatLngZoom` 收起逻辑。
  - **导航搜索与路线规划重构（`S3-2`）**：
    - `NavSearchScreen.kt`：顶栏接入阶段 1 `SlmBackButton`（44dp）+ Apple 风格自绘 `SearchInputField`（44dp、`SlmShapes.md`、聚焦边框过渡、`drawWithCache` 放大镜、一键清除 `×`、`ImeAction.Search`）；状态栏重构为优先级 `sealed interface SearchBanner`（`Error > Progress > Info > None`）分离搜索与算路状态，杜绝串话；列表 ↔ 路线预览包 `AnimatedContent`；`LazyColumn` 补稳定 `key` + `Modifier.animateItem()` + `0.5dp` 分割线，POI 地址改 `colors.muted` + `12sp` 单行省略 + `slmPressable`；路线方案 Tab 改三行等宽数字紧凑排版防孤字换行；底部主按钮在算路/无方案时降透明度显示"规划路线中…"。
  - **全屏地图顶栏与悬浮控件统一（`S3-3`、`S3-6`）**：
    - `MapScreen.kt` / `SettingsButton.kt`：`MapChrome` 顶栏与 `TrafficLightCapsule` 合并入同一顶部 `Column(spacedBy(8.dp))` 顺流排布，根治 360dp 窄屏横向碰撞；收起按钮 / 搜索胶囊 / 设置按钮统一 `44dp` 高度 + `CircleShape`/`SlmShapes.pill` + `slmFloatingCard(..., strongBorder = true)` + `slmPressable`，右下角定位按钮统一 `48dp CircleShape` + `drawWithCache`，左下角车速卡片接 `slmFloatingCard(SlmShapes.lg)` + `heroNumber(36.sp)` + `11sp` `"KM/H"`；`MapLegend`（`S3-6`）清理 `S0-1` 遗留死分支 `ring` 并统一 `slmFloatingCard(SlmShapes.md)`。
  - **红绿灯胶囊色觉友好与导航 HUD 精修（`S3-4`）**：
    - `TrafficLightCapsule.kt`：单行 `SlmShapes.pill` / 多行动态 `SlmShapes.lg(20dp)` + `slmFloatingCard`；每个方向紧凑新增 `"红"` / `"黄"` / `"黄闪"` / `"绿"` 11sp 等宽不折行辅助字（`"黄闪"` 通过 `graphicsLayer` 复用 0 重组闪烁），支持 360dp 窄屏与多方向防溢出保护；`fromTop` 适配顶栏 `Column` 顺流布局。
    - `NavHud.kt`：清除残留 `SlmEase` 与 `hudCardBorder`；转向卡、偏航/到达横幅、底部车速卡全面接入 `slmFloatingCard`、`SlmTypography`、`tnum` / `heroNumber` 与 `11sp` `"KM/H"`；`EtaStrip` 严格遵循同心圆角（外 `24dp` - 内边距 `10dp` = 按钮 `14dp`、`44dp` 触控高度、去掉 1.5dp 灰边、`"取消总览"` 精简为 `"跟随"` 并接 `slmPressable`）；`NavAnimated` 改方向弹簧 + 短淡入淡出。
  - **巡航与导航车道组件合并（`S3-5`）**：
    - `LaneGuide.kt`：完整保留 `NavHud.kt` 最新 90° 圆角直角分叉与优化杆身比例，抽离为 `ManeuverVectorIcon`、`SharedLaneGlyph`、`resolveSharedLaneGlyph`、`LaneGuide`（巡航）与 `NavLaneGuideRow`（导航），全部改 `quadraticTo` + `drawWithCache` 缓存；统一 12dp 圆角、0.5dp 描边、推荐车道蓝色淡底+蓝边、`horizontalScroll` 防溢、特型车道文字与 `EMPTY` 无边框留白；`NavHud.kt` 保留 `internal enum class LaneGlyph` 与 `laneGlyphFor` 委托桥接以确保 `LaneGlyphTest` 100% 通过。
  - **阶段 3 实机补充精修（2026-12-04）**：
    - 主页 ↔ 地图页柔缓长尾手感（`Motion.kt` / `CruiseScreen.kt` / `MapScreen.kt`）：保留 `HOME_MAP_ZOOM = 18f` 与 `detailMapZoom(homeScale)` 同屏比例连续性及阶段 2 原子 `newLatLngZoom` 收起与防重影快照；新增临界阻尼柔缓弹簧 `SlmMotion.MapTransitionSpring(1.0f, 170f)`、`MapFadeInSpec(320ms)`、`MapFadeOutSpec(240ms)`，并将 `MAP_ZOOM_ANIM_MS` 对齐至 `580ms`，恢复丝绒般长尾减速感且保持随时可打断。
    - 导航「总览 ↔ 跟随」双向镜像平滑过渡（方案 A，`BaiduNavSource.kt` / `MapScreen.kt` / `CruiseScreen.kt`）：进入总览跳过触发全网路况重载的 `manager.fullView(true)`（保留主路线实时拥堵色，彻底消除二次拉高与路况重刷卡顿），通过公开 `getZoomToBound` 计算 2D 全览目标，并与退出总览共用 `glideNativeCamera` 480ms 墨卡托指数耦合 + 原生 `MapController.setMapStatus`（同步插值 `yOffset`/`yScreenOffset` 与 3D 俯角，极短路线 `|z1-z0|<0.05` 降级线性插值）；支持半路打断从实时原生位置反向接力、`overviewGliding` 防污染锁、空路线/退化包围盒容错、减动效直落、以及 `guideSession` + `640ms` 超时交接保护。
    - 进入总览主线程卡顿消除（`MapScreen.kt` / `NavTrace.kt`）：`AndroidView.update` 在 `navActive == true` 时跳过 750–3,593 点无效路线数组映射并去重 `uiSettings` 调用；`NavTrace.log()` 普通日志改为后台单线程异步落盘（保留 `writeCrash()` 同步 `fd.sync()`）。
  - **阶段 4 交接提示**：`SettingsScreen`、`AccelScreen`、`LimitSign` 本阶段零触碰；阶段 4 可直接复用 `SlmTopBar`、`slmFloatingCard`、`slmPressable`、`SlmMotion` 与 `SlmTypeTokens` 完成设置页、加速页和限速标志收尾。
- **阶段 4**：[待执行]