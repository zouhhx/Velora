# IMPLEMENTATION_STATUS.md — v3.0.0+ 实施记录与历史索引

> 基线：**v3.1.1 / versionCode 40**（发行 tag `v3.1.1`，2026-12-11）。
> 本文只记录 **v3.0.0 及之后** 的实施；v2.9.2 → v3.0.0 的全部历史明细已冷归档（见 §3 历史索引）。
> 纪律：**代码修改不等于问题解决；未执行的测试不记为通过。**

---

## 1. 状态口径（沿用，勿改语义）

`尚未开始` / `正在处理` / `代码已修改，等待验证` / `已验证解决` / `部分解决` / `等待产品决策` / `等待设备或真实道路验证` / `暂缓处理` / `不再适用/已撤回` / `回归`

- “代码已修改，等待验证”= 有实际代码变更但无真机/道路验收，**不得写成已解决**。
- “部分解决”= 只覆盖部分触发路径，剩余路径仍保留在原记录中。
- 证据等级见 `README.md` §8（【代码确认】/【单测确认】/【真机确认】/【未验证】/【阻塞】/【历史】）。

---

## 2. 当前发版基线事实（v3.1.1 / 40）

| 项 | 值 |
|---|---|
| 版本 | `versionName "3.1.1"` / `versionCode 40`（`2.10.0` 按既定规则跳过） |
| 发行 tag | `v3.1.1`；历史 tag `v3.1.0`（`4e2e071`）/`v3.0.0`（`069c57f`）/`v2.9.5`（`d589dcd`）/`v2.9.4`/`v2.9.3`/`v2.9.2` 保留 |
| 远端 | `origin` = `https://github.com/zouhhx/Velora.git`（GitHub Release 已上线） |
| 自动化基线 | JVM **332 / 330 passed / 0 failures / 2 live skipped**（`app/src/test` 324 + `app/src/testDebug` 8）；`assembleRelease`（含 `lintVitalRelease`）通过；instrumentation 4/4 为 2.9.4 历史记录 |
| 公开发行包 | `Velora-v3.1.1-public.apk`（已上传 GitHub Release `v3.1.1` 存档，本地已清理，`124,403,427` bytes / 118.64 MiB，SHA-256 `5DA1AE65E72E4F2A872B0BE7C6E94D95C5523A37C1F995575EBCC43526F8F4C8`，`debuggable=false`，已按发版决策内置地图 AK + 服务端 `HORIZON_AK` + MiMo Key 以支持开箱即用，**不含** `HORIZON_SK` 与任何 Debug 诊断/演示/模拟页，签名 SHA-1 不变；不纳入 Git，Git 源码保持零密钥） |
| 本机调试包 | 按需经 `gradlew.bat assembleDebug` 本地构建（含 `local.properties` 凭据，**不外发**）；`dist/Velora-preview-debug.apk` 仍为 `b81fd2b` 产物未覆盖 |
| 备份分支 | `backup/full-audit-20261203`（本机留存，未合入）；`exp/nav-activity` 已结项归档；旧公开快照分支 `public-main` 已于 2026-12-09 删除 |

### 2.1 v3.0.0 由哪些批次组成（摘要，明细见归档）

| 批次 | 提交 | 一句话 | 归档位置 |
|---|---|---|---|
| B17 | `a19f41f` | 导航态电子眼/区间/超速提醒对齐主页（`NavAlertResolver`）、HTTP 巡航码值 53 与丢星重置修复、`PassedCameraTracker` 过点淘汰、主页 160 满表动态限速牌与贴底三档排版、Debug 双演示沙盒 | `archive/IMPLEMENTATION_STATUS_2.9.5_TO_3.0.0.md` §39 |
| B18 | `6ccbf0c` | 历史审计高危项加固：`SecretStore` 瞬时异常保盘、算路回调异常护栏 + `_state` 原子更新、`TtsPlayer` 离主线程 `prepare()` 与孤儿 WAV 清理、Horizon 红绿灯 1Hz 轮询去冻结、`CruiseUiState` 脱敏、零百定位引用计数与 FUSED 卫星数对齐 | 同上 §40 |
| B19 | `00f59f7` | 冷启动首次展开小地图掉帧优化：`bindHost` 零 I/O 绑定 + `shouldTriggerNaviInit` 延后 `BaiduNaviManager.init()`、`MapChrome` 空闲离布局预热、根部 6 字段 `CruiseShellSettings` 遥测隔离、展开首帧冗余 JNI 守卫 | 同上 §41 |
| 发版 | `ee7e347` / `069c57f` | 版本号 3.0.0/38、源码零密钥核验、公开 Release 包构建与安全核验、v3.0.0 展示页与根 `README.md` 更新 | 同上 §42 |

---

## 3. 历史索引（冷归档，按需翻查）

| 想查什么 | 去哪里 |
|---|---|
| v2.9.2 原始全量技术审计（**只读原件，禁止修改**） | `archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` |
| v2.9.2 → v2.9.5 封版前实施详情（B1–B8、§3–§31） | `archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md` |
| v2.9.5 → v3.0.0 累计实施明细（B9–B19、§32–§42，含批次总览表） | `archive/IMPLEMENTATION_STATUS_2.9.5_TO_3.0.0.md` |
| UI 重构阶段 0–4 施工总纲与逐阶段交接日志 | `archive/UI_REFACTOR_PLAN.md`（现行规范见 `DESIGN_SYSTEM.md`） |
| 独立 NavActivity 实验失败结项 | `archive/EXP_NAV_ACTIVITY.md` |
| 2.9.3/2.9.4 地图恢复专项验收 | `archive/MAP_RESTORE_ACCEPTANCE.md` |
| 早期版本演进与失败尝试 | `archive/DEVELOPMENT_HISTORY.md` |
| 2.9.2 时代 Bug 正文 / 冻结期结论 / 编号历史 | `archive/BUG_TRACKER_2.9.2_TO_2.9.5.md` |
| Q-01～Q-28 全部历史问题（含已关闭项论证） | `archive/OPEN_QUESTIONS_2.9.2_TO_2.9.5.md` |
| 已被推翻的历史阶段性决策（如 2.9.2 冻结期规则） | `archive/DECISIONS_2.9.2_TO_2.9.5.md` |

---

## 4. v3.0.0+ 实施记录

> 新批次在此追加，格式沿用归档文件的「背景 / 实际改动 / 验证状态（严格区分证据等级）」三段式。
> 记录时必须写明：提交 hash、日期、涉及符号、**证据等级**（单测 / 室内冒烟 / 真机演示 / 真实道路路测），以及未验证项的去向（`BUG_TRACKER.md` 或 `OPEN_QUESTIONS.md`）。

### 4.1 v3.1.0（versionCode 39）零百加速重构、本地 MiMo 离线语音与设置页收口（2026-12-10，tag `v3.1.0`）

- **背景**：零百加速原界面文字过载（顶栏双文字胶囊、圆环 3 行堆叠、下方说明与双操作按钮）且与主页仪表视觉不统一；加速过程缺少低延迟离线 60/100 语音提示；终点确认 `endKmh - 2.0` 对真实驾驶松油门/电车动能回收过严；历史记录单条删除缺防误触确认且显示多余的 `1.0 Hz`；设置页「导航视角高度」下方小字偏繁琐。
- **实际改动（严格限定零百模块 + 设置页 1 行删除，不触碰导航/巡航/定位/共享组件）**：
  1. **测速核心与状态机**（`ZeroHundredSession.java`、`AccelViewModel.kt`）：
     - `FINISH_PENDING` 放宽正常减速容差至 `12 km/h`（0–100 时下一帧 `≥ 88 km/h` 确认有效），同时在过终点帧增加 `25 m/s²` 瞬移防护；`t0Ns` 严格保持在纯 GNSS 时钟域（不混用跨时钟域 IMU 时间戳）；新增运行中实时 `getCrossing60Ms()`；
     - 自动待命流程（进页自动待命，去除「开始准备」「重置」）；日常低速误触（`< 40 km/h`）静默回退待命、不弹错误、不写入 SQLite 历史；修复 `INVALID` 时进度弧误跳 100% 的问题。
  2. **本地预制 MiMo 离线语音**（`AccelMilestoneTracker.kt`、`AccelVoiceCuePlayer.kt`、`res/raw/accel_*.wav`）：
     - 预生成 5 套 MiMo 音色（默认/冰糖/茉莉/苏打/白桦）×「六十」「一百」共 10 个裁剪后 WAV（总计 291.4 KiB），经 `SoundPool` 离线低延迟播报并申请 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` 混音压低；
     - 严格由原生 GNSS 速度触发（不用预测显示速度）；零百默认使用**冰糖**音色（独立存 `velora_accel_prefs`，不影响导航与设置页音色）。
  3. **零百极简 UI 重做与历史页精修**（`AccelScreen.kt`）：
     - 顶栏改用统一 `SlmTopBar` + 纯图标语音/历史按钮；表盘对齐主页 `SpeedGauge` 渐变弧、`Light` 字重、无定位呼吸态 `—` 与 60 km/h 刻度点；精简下方说明与底部按钮（按需仅显「取消」/「重测」）；
     - 历史页单条删除 `×` 增加极简 `SlmDialog` 二次确认（「删除这条记录？」+「取消 / 删除」），元信息行去除 `1.0 Hz` 采样率文字。
  4. **Debug 专属零百桌面模拟器**（`app/src/debug/.../feature/accel/{AccelDebugSimulator,ui/AccelDebugControls}.kt` + `app/src/release/` 空壳桩）：
     - 仅在 Debug 包提供「模拟」面板（5 套 1 Hz 合成剧本 + 5 音色离线试听 + 可选写入历史），Release 包零包含（DEX 类描述符实测 0 命中）。
  5. **设置页微调**（`SettingsScreen.kt`）：仅删除「导航视角高度」下方 1 行 `hint` 小字。
  6. **发版配置与文档**：`app/build.gradle` 升至 `3.1.0 / 39`，同步根 `README.md` 与 `project-docs/`，构建并签发 `Velora-v3.1.0-public.apk`。
- **验证状态（严格区分证据等级）**：
  - **【单测确认】**：JVM **320 / 318 passed / 0 failures / 2 live skipped**（+12 条：`AccelMilestoneTrackerTest` 5、`ZeroHundredSessionTest` 2、`AccelHistoryFormatterTest` 1、`AccelDebugSimulatorTest` 4）。
  - **【构建与安全核验确认】**：`assembleRelease`（含 `lintVitalRelease`）、`zipalign -P 16`、`apksigner verify`（原签名 SHA-1 不变）、16 KB 核验、`debuggable=false`、DEX 零 Debug/模拟类残留、10 个 WAV 打包、源码零密钥核验均通过。
  - **【真机模拟确认（2026-12-10）】**：用户在真机通过 Debug 桌面模拟面板与试听器验收通过零百界面、深浅色风格、自动待命交互、离线冰糖语音效果与历史页单删弹窗。
  - **【未验证（等待真实道路 / 有车后实测）】**：真实道路 1 Hz 0–100 成绩精度、实车 100 km/h 听语音松油门/电车动能回收减速与 `12 km/h` 终点容差匹配、实车振动下 `AccelAssistSensor` 误触率、车载蓝牙闲置唤醒是否吞字 —— 均保留为待验证项，登记于 `BUG_TRACKER.md` §3.3 与 `HANDOFF.md` §3。

### 4.2 v3.1.1（versionCode 40）全端警示口径统一、巡航全屏红光闪烁与移除超速提示音（2026-12-11，tag `v3.1.1`）

- **背景**：核查发现在超视距过期/断开、仅剩 HTTP 巡航时，主页 `CruiseViewModel` 仍硬传 `road.speedLimit` 导致主表永不标红，且导航态 `NavAlertResolver` 为道路限速优先；巡航态严重超速仅表盘/徽章轻呼吸，余光提醒不足；真机实听超速提示音后决定彻底移除超速提示音，严重超速聚焦极简纯视觉警示。
- **实际改动**：
  1. **巡航主页**（`CruiseViewModel.kt`）：抽出纯函数 `buildCruiseUiState` 与 `isCruiseSevereAlertActive`；彻底划清「提示（道路限速仅展示）」与「警示（仅以当前活跃电子眼/区间自身限速判定，绝不回退道路限速）」；补齐 `approachingNear` 防止远距相机遮蔽接近区间；彻底移除巡航/导航超速提示音触发与 `soundEnabled`。
  2. **导航态**（`NavAlertResolver.kt`、`CruiseScreen.kt`）：`enforcementLimit` 移除 `displayRoadLimit` 参与，全端统一仅以活跃电子眼/区间自身限速判定警示；移除 `onNavSevereAlert` 提示音调用。
  3. **巡航态全屏四边红光闪烁**（`ui/component/SevereEdgeGlow.kt`、`NavHud.kt`、`CruiseScreen.kt`、`CruiseDemoActivity.kt`）：将导航态原四边红光抽为共享纯绘制组件 `SevereEdgeGlow`（100% 触摸穿透），接入巡航主页 `CruiseLayer` 与巡航演示页，在单点或区间均速 `SEVERE` 时同步呼吸闪烁。
  4. **彻底移除超速提示音与设置项**（`SettingsScreen.kt`、`SettingsActivity.kt`、`SettingsRepository.kt`、`CruiseDemoActivity.kt`、`NavAlertDemoActivity.kt`、`CruiseDemoScenario.kt`、`NavAlertDemoScenario.kt`）：删去设置页「超速提示音」开关、相关设置字段与双演示沙盒中的提示音触发及「有声/静音」状态标签（`BeepPlayer` 仅保留供百度原生导航 TTS 音效占位符使用，不再参与超速提醒）。
  5. **多源共存与纯 HTTP 降级核验**：`BaiduHorizonProvider`、`BaiduCruiseProvider`、`RoadDataMerger` 在超视距过期/断开时可平滑降级至纯 HTTP 巡航（道路限速牌隐藏，电子眼/过点淘汰/区间测速及电子眼限速警示闭环），已补单测锁定。
  6. **发版配置与文档**：`app/build.gradle` 升至 `3.1.1 / 40`，同步根 `README.md` 与 `project-docs/`，构建并签发 `Velora-v3.1.1-public.apk`。
- **验证状态（严格区分证据等级）**：
  - **【单测确认】**：JVM **332 / 330 passed / 0 failures / 2 live skipped**（+12 条：`CruiseAlertLogicTest` 7、`NavAlertResolverTest` +1、`RoadDataMergerTest` +2、`BeepWaveformTest` 2；同步更新 `CruiseDemoScenarioTest`）。
  - **【构建与安全核验确认】**：`assembleRelease`（含 `lintVitalRelease`）、`zipalign -P 16`、`apksigner verify`（原签名 SHA-1 不变）、16 KB 核验、`debuggable=false`、DEX 零 Debug/演示/模拟类残留、10 个零百 WAV 打包、源码零密钥核验均通过。
  - **【真机演示确认（2026-12-10）】**：用户在真机经 Debug 演示页验收通过电子眼自身限速标红逻辑与巡航态全屏四边红光闪烁效果。
  - **【未验证（等待真实道路 / 有车后实测）】**：超视距过期纯 HTTP 巡航降级、基于电子眼/区间自身限速的巡航与导航实车标红/红光警示表现仍为【未验证】，登记于 `BUG_TRACKER.md` §3.1 与 `HANDOFF.md` §3。

### 4.3 待办（截至 2026-12-11）

- `v3.1.1` 已发版；未决与待真实道路验证项统一维护在 `OPEN_QUESTIONS.md` 与 `BUG_TRACKER.md`，发版后待办见 `HANDOFF.md` §3。
