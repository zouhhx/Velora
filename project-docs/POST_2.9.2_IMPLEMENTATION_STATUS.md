# POST_2.9.2_IMPLEMENTATION_STATUS.md

> 从 **v2.9.2** 起的长期累计实施记录。不是 v2.9.3 专属文件，后续版本继续在本文件追加，不重建、不清空。
>
> 代码基准：起始 `main` / `v2.9.2` HEAD `6cbbb45`，应用代码基线 `bbdc2a6`，`versionCode=34`。
>
> 问题基准：[`VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`](VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md)。通过 `VA-*` 编号逐一对应。
>
> 最近更新：**2026-12-04（`main` HEAD `9db33d5`，在 `v2.9.5` 基础上累计完成四模块全量 Bug 审计分批合并、设置页重构与独立 Activity 化、全局外观模式与百度导航夜间防眩目改造，见 §32–§35）**。**代码修改不等于问题解决；未执行的测试不记为通过。**

## 1. 状态口径

- `尚未开始`
- `正在处理`
- `代码已修改，等待验证`
- `已验证解决`
- `部分解决`
- `等待产品决策`
- `等待设备或真实道路验证`
- `暂缓处理`
- `不再适用/已撤回`
- `回归`

说明：
- “代码已修改，等待验证”表示已有实际代码变更，但没有真机/道路验收；不能写成已解决。
- “部分解决”表示只覆盖了原问题的一部分触发路径，剩余路径仍保留在原 VA 记录中。
- “不再适用/已撤回”保留原始审查记录，不重新采用已撤回的判断。
- `VA-E02` 是原报告中的 **A 类测试债**，不是 E 类撤回项；不得和 `VA-R*` 撤回项混写。

## 2. 批次总览

| 批次 | 版本/提交 | 范围 | 自动化结果 | 真机/道路 |
|---|---|---|---|---|
| B1 | `930784b`（post-2.9.2，未发版） | D03/I01/I04/I05/F05/F06/N09/M01/M04；P01 部分；E02 部分 | `testDebugUnitTest` 118/0 failures/2 skipped；`assembleDebug` 成功 | 未执行 |
| B2 | `5290ed6`（post-2.9.2，未发版） | P01/P02/P03、D01/D02、F01/F02；E02 继续部分 | `testDebugUnitTest` 125/0 failures/2 skipped；`assembleDebug` 成功 | 未执行 |
| B3a | `a33f1e7`（post-2.9.2，未发版） | B2 验证接缝、Provider 生命周期测试、D01/D02 来源有效性加固、F01/F02 token 补测 | 该提交后单测 132/0/2；B3b 后最终 134/0/2 | 未执行 |
| B3b | `57452d5`（post-2.9.2，未发版） | I02 区间配对、N01/N02/N03 失败闭环、N04 部分 guard | 最终 `testDebugUnitTest` 134/0 failures/2 skipped；`assembleDebug` 成功 | 未执行 |
| B4 | 已收官（`5021599`、`0f21dc6`、`fb896af`、`964ade6`、`b7e3124`、`98947fd`、`aada233`、`f9ece15`、`ed3c691`、`bec0593`、`7419b76`、`850d91a`、`32ac15f`、`851aacb`） | 文档一致性、C01 采集器、F01/F02 instrumentation、N05–N08、P04/P05、M03、S01、M02 证据日志、L02/L03、F09、F11、F07、F03、N04、F08、Q24–Q28、Q21、地图恢复、配额节流、AUTH 脱敏 | JVM `151/0/2`；`assembleDebug` 成功；instrumentation 4/4（SM-S9210） | 室内已验（4/4 + 一次导航启停） |
| B5 | `16797e8`（2.9.4/36，封版） | 仅 F10/F01/F02/G03 四项：RESUMED 门控、启动 token 边界、真实/演示互斥、Horizon 真实 loc.ts | JVM `166/0/2`；lint 0；`assembleDebug` 成功 | 2026-11-22 装机冒烟通过：主页定位/限速、演示、真实导航启停正常；极窄窗口/G03 道路样本顺路观察 |
| B6 | 工作区（基于 `614d24c`/v2.9.4，未提交） | 开源脱敏、双 AK 配置/加密存储、空配置与权限过期退避、日志脱敏 | JVM `175/0/2`；lint 0 errors；`assembleDebug` 成功 | 未真机；动态地图 AK 注入待验证 |
| B7 | 工作区（基于 `main`，未提交） | 零百加速整合：设置入口 + 独立 Activity + 旧核心状态机/计算/记录 + 浅色 UI | JVM `195/0/2`；lint 0 errors；`assembleDebug` 成功 | 未真机/真车；无 adb 设备 |
| B8 | 工作区（基于 `main`，未提交） | 设置二级页/SHA-1 复制、加速度计辅助接回、零百 UI 极简化 | JVM `198/0/2`；lint 0 errors；`assembleDebug` 成功 | 未真机/真车；传感器与二级页待实测 |
| B9 | `3f18d96`..`7c0fa00`（post-2.9.5，2026-11-29 ~ 12-01） | 根目录 `README.md` 完善与表格收敛、身份信息脱敏、清理原始审计聊天记录并记录历史清理 | 文档改动 | — |
| B10 | `09d23d3`..`0b18a2c`（6 个单主题提交，2026-12-04） | 全量四模块 Bug 审计并分批合并：导航退出复位/备选气泡/Glide 4/单指拖动 `yOffset`/总览/转向车道播报、HTTP `lane_info`/区间限速与中点/配额分类、导航线程安全与 TTS/搜索隔离、核心并发/SecretStore/FGS/MainActivity、零百与 UI 动画/重叠/触摸防护 | JVM `204/0/2`；lint 0 errors；`assembleDebug` 成功 | Glide 4 崩溃与拖动跳变已由真机定位；全量修复待真机复测 |
| B11 | `1e35c78`..`c6b614b`（4 个提交，2026-12-04） | 设置页简洁重排 + GitHub 链接；将设置页与数据服务页升级为独立原生 `SettingsActivity`/`DataServicesActivity`，消除 OpenGL 底图离屏合成导致的转场卡顿掉帧；缓存 `SettingsRepository.latest` 与异步缓存 `AppSigningInfo.sha1` | JVM `204/0/2`；lint 0 errors；`assembleDebug` 成功 | 待真机复测（已传 Google Drive `Velora-settings-ui-debug.apk`） |
| B12 | `9db33d5`（`main` 当前 HEAD，2026-12-04） | 百度 Map-Navi 9.0.2 日夜机制字节码排查；设置页改为全局「外观模式」（跟随系统/浅色/深色）+ 导航夜间防眩目联动；修复 `TextureMapView` 底图主题控制链、零百页与核心 UI 深色适配 | JVM `210/0/2`（含新增 6 条 `ThemePolicyTest`）；lint 0 errors；`assembleDebug` 成功 | 待真机复测 |

## 3. B1 成果核对（接续时已复核）

- 当前代码基准与 `930784b` 一致；`d3c2a5a` 已把审查总报告与第一版实施记录入库。
- 全量索引覆盖 59 个 VA；B1 涉及的 9 个 VA 均已按“代码已修改，等待验证”记录，没有一项写成“已验证解决”。
- `VA-P01` 当时仅记录 `startCruise()` 清理为部分解决；B2 已继续补齐，见 §4.1。
- `VA-E02` 原始状态为 `A/P3`（测试覆盖不匹配），不是 E 类撤回；累计实施记录保持“部分解决”。
- `VA-R01–R07` 保持“不再适用/已撤回”。
- 两份长期文档中，原始审查总报告未被 B1/B2 修改；本文件持续追加。

## 4. B2 实际变更

### 4.1 VA-P01 / P02 / P03 Provider 数据生命周期
- 文件：`BaiduCruiseApi.kt`、`BaiduCruiseProvider.kt`、`BaiduCruiseApiTest.kt`
- 变更：
  - `BaiduCruiseApi` 保存并取消当前 `okhttp3.Call`，不再只取消协程。
  - Provider 使用 `runGeneration` 区分 start/stop 会话，`dataGeneration` 区分道路数据失效代际。
  - 迟到的 HTTP 响应必须同时匹配 run/data generation 且 job active 才提交。
  - `stopCruise()`、空 `GpsSample()` 显式失效、最后可信定位超过 5s、启动新会话均清空旧道路/轨迹/区间累计。
  - HTTP 响应提交与 GPS 重算统一在 `roadLock` 下串行化，避免读改写覆盖。
  - 失效后重置 30s 刷新调度，保证新 GPS 恢复后无需等待旧计时器。
- 测试：新增 `BaiduCruiseApiTest` 1 条，验证真实 Call 取消；`testDebugUnitTest` 125/0/2；`assembleDebug` 成功。
- 仍缺：Provider 层“迟到响应拒绝提交”和并发读改写没有 instrumentation/真机集成测试；真实网络恢复时序未验证。

### 4.2 VA-D01 / D02 限速对象语义
- 文件：`RoadData.kt`、`BaiduMappers.kt`、`BaiduHorizonProvider.kt`、`MergedBaiduProvider.kt`、`CruiseViewModel.kt`、`CruiseScreen.kt`、`BaiduMappersTest.kt`、`RoadDataMergerTest.kt`
- 产品语义（用户已明确）：当前道路限速、前方摄像头限速、区间限速是独立对象；道路限速未知时不允许用摄像头限速填充；两处 UI 分别显示各自数据。
- 变更：
  - `RoadData` 新增 `cameraSpeedLimit` 与 `intervalSpeedLimit`，`speedLimit` 只表示当前道路/链接限速。
  - HTTP 映射不再把 `camera.speed_limit` 提升为 `speedLimit`；最近测速相机自己的限速进入 `cameraSpeedLimit`，区间起终点限速进入 `intervalSpeedLimit`。
  - `MergedBaiduProvider` 的摄像头限速跟随 cameraSource，区间限速跟随 interval 来源；道路限速不再由 HTTP 摄像头值兜底。
  - `CruiseUiState.cameraLimit` 供 `CameraCapsule` 使用；`LimitSign` 仍使用道路限速；区间平均判定改用 `intervalSpeedLimit`。
- 测试：`BaiduMappersTest` 验证 HTTP 摄像头限速不进入道路限速、且区间限速独立；`RoadDataMergerTest` 验证道路/摄像头限速分离、区间限速跟随 interval 来源。
- 仍缺：跨源字段级新鲜度、timestamp/confidence 取 max、valid OR、route_id/linkId 混装仍未处理，因此 D02 只记“部分解决”；真实道路不同限速场景未验证。

### 4.3 VA-F01 / F02 导航启动意图与演示状态
- 文件：`NavStartGate.kt`、`CruiseScreen.kt`、`NavStartGateTest.kt`
- 变更：
  - 用 `NavStartGate` 单次 token 取代布尔 `pendingStart`；320ms 延迟到期只消费仍有效的 token。
  - 重新打开搜索、页面返回、地图页失活、开启演示都会取消旧 pendingStart。
  - 新目的地生成新 token；旧 token 不再启动。
  - HUD 退出与系统返回在 demo/navActive 共存时同时关闭演示并停止真实 guide。
- 测试：`NavStartGateTest` 3 条覆盖单次消费、新请求使旧 token 失效、cancel 后拒绝消费。
- 仍缺：320ms 窗口的 Compose UI 自动操作/真机测试；真实导航启动流程未被设备验证。

### 4.4 VA-E02 测试覆盖
- B2 新增 7 条测试：`BaiduCruiseApiTest` 1、`BaiduMappersTest` 1、`NavStartGateTest` 3、`RoadDataMergerTest` +2。
- 累计 125 tests / 0 failures / 2 skipped；仍无 Compose UI、MapView 生命周期、真实 SDK 回调自动化。

## 5. B3 实际变更

### 5.1 接续时状态核对

- 当前 `main` HEAD 最终推进到本阶段提交；接续时 HEAD 为 `7be25be`，工作区干净。
- `5290ed6`、`7be25be` 存在；B2 状态行、125/0/2 测试记录、59 个 VA 索引与两份长期文档一致。
- 原始审查总报告未被 B1/B2/B3 改写；本文件继续追加实际实施结果。

### 5.2 P01 / P02 / P03 Provider 生命周期验证

- 新增 `CruiseRoadApi` 测试接缝；`BaiduCruiseProvider` 可注入 `scope`、`nowMs`、`pollIntervalMs`，未改变生产默认行为。
- 新增 `BaiduCruiseProviderLifecycleTest` 5 条：stop 后迟到响应拒绝、stop→restart 旧响应不覆盖新会话、短定位中断保留、超 5s 清理、显式 reset 与 GPS 重算保持字段。
- 仍缺：多并发 instrumentation 压力测试、真实网络恢复时序；不把 JVM 测试等同真机。

### 5.3 D01 / D02 限速语义与来源有效性

- `RoadDataMerger` 只允许 `isValid=true` 的源贡献限速、摄像头、区间、identity、timestamp、confidence；失效快照不再借新时间戳混入。
- 新增测试：无效 Horizon 不能把旧限速/摄像头/roadId/timestamp/confidence 借给有效 HTTP；非测速 Horizon 回退 HTTP 时 `cameraSpeedLimit` 正确。
- 仍缺：按字段独立时间戳/新鲜度、route_id 与 linkId 语义归一化、HUD Compose instrumentation 测试。D02 保持“部分解决”。

### 5.4 F01 / F02 启动意图验证

- `NavStartGateTest` 增加“重开搜索取消旧 token、新目的地获得新 token”场景。
- 仍缺：320ms 窗口 Compose UI 自动操作、页面返回/系统返回与演示切换的真机验证；不把纯 token 单测写成完整 UI 验收。

### 5.5 I02 区间起终点配对

- `IntervalTracker` 改为最近起点 + 其后最近终点配对；同 link 用 offset 差，跨 link 用距离差；删除距离求和反例。
- `IntervalTrackerTest` 新增跨 link 1000m 反例和“已过终点/后续区间不误配”用例。
- 仍缺：真实跨 link、多区间、弯路端点语义；当前跨 link 长度仍是线性近似，需要道路原始数据。

### 5.6 N01 / N02 / N03 导航失败闭环

- N01：init 失败/同步异常复位状态并通知等待中的算路结果；允许下一次显式重试。
- N02：`startGuide` 失败统一 `failGuideStart()` 恢复共享场景和 App 状态，不盲调部分初始化 manager 的完整生命周期。
- N03：stop 保留 manager 句柄直到最终 `onDestroy`，分别保护三个生命周期调用，调用 `removeNaviListener`；600ms verify 加 `guideActive` 检查（N04 部分）。
- 仍缺：静态百度 SDK 无法在 JVM 单测中注入 init/onCreate/onDestroy 异常；需真机注入式验证。

### 5.7 C01 未实施说明

- VA-C01 保持“尚未开始”。前向过滤需要原始 camera_list、path/link/angle、弯道和平行路样本；在缺少证据前不擅自用 0° 航向或直线距离构造规则，避免漏报。

## 6. B4 实际变更（已收官）

### 6.1 起点与范围

- 起点：`main` / HEAD `1a606cb`，工作区干净，134 tests / 0 failures / 2 skipped。
- 路线沿用既定顺序：C01 → F01/F02 → N05–N08 → P04/P05、M02/M03、S01；I03/O04 保持等待产品决策。
- 2026-11-20 先做文档一致性修订（`5021599`），只改文档，不改业务语义。
- 原始审查报告 `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 未修改。

### 6.2 VA-C01 原始 camera_list 采集（暂缓，采集器已交付 `0f21dc6`）

- 状态：**暂缓处理（采集能力已就绪，过滤未实现）**。用户 2026-11-20 明确原始数据暂时无法路测，先暂缓；采集器/格式/分析脚本保留，随时可用。
- 新增（debug-only，release 不启用）：
  - `data/log/CameraTrace.kt`：写 `diag/camera-trace.jsonl`；HTTP 响应 + 最多 1 Hz GPS；8 MB 轮转为 `.1`；不接收 URL/AK。
  - `data/log/CameraTraceJson.kt`：JSONL v1 schema，纯函数，JVM 可测。
  - `BaiduCruiseApi`：新增 `CruiseTraceSink` / `CruiseCallTrace`，请求成功后写入；调用包 `runCatching`，不影响请求路径。
  - `BaiduCruiseProvider`：可用 GPS 每秒最多写一行；仍只走原有数据链。
  - `AppGraph`：仅 debug 构建注入 trace；release 传 null。
  - `NavDiagActivity`：新增“分享 camera trace”，诊断报告附 tail。
- 规范与工具：`project-docs/VA_C01_CAMERA_CAPTURE_FORMAT.md`、`tools/camera_trace_analyze.py`。
- 测试：`CameraTraceJsonTest` 6 条（字段完整性、空 point_list、body 截断、无 AK/URL、未知航向/速度、meta）。
- 真实执行：C01 提交时 `testDebugUnitTest` **140 / 0 failures / 2 skipped**，`assembleDebug` 成功；加入 N05 后累计 **143 / 0 / 2**（见 §6.4）。
- 未做/未证明：
  - 没有真实 `camera_list` 样本；前向过滤、阈值、淘汰策略均未实现；
  - 未在真机验证落盘/分享；
  - 分析脚本只在合成样本上跑通，未用真实道路数据校准。
- 收口条件：按规范 §4 跑 S1–S4，导出 `camera-trace.jsonl`，用分析脚本回答规范 §6 的五个问题后，再决定是否实现过滤。

### 6.3 VA-F01/F02 320ms 窗口验证（`0f21dc6`，部分解决；SM-S9210 4/4 通过）

- 代码：把 320ms 启动窗口抽成 `ui/nav/NavStartWindow.kt` 的 `NavStartWindowEffect`；`CruiseScreen` 改为调用它。token 生成/消费、`live`/`showSearch` 取消、失败回搜索的语义保持不变。
- 测试：新增 `app/src/androidTest/.../NavStartWindowTest.kt` 4 条（真机/模拟器 Compose 测试）：
  1. 等待 A 期间改选 B → 只启动 B；
  2. 等待期间重开搜索 → 不启动；
  3. 等待期间开启演示 → 不启动；
  4. 已消费的 token 不会二次启动。
- 构建：`assembleDebugAndroidTest` 成功，测试 APK 已生成。
- **执行结果：三星 SM-S9210 / Android 16 上 4/4 通过。**
  - 2026-11-20 13:27 开启 USB 调试后，`ANDROID_SERIAL=RFCX91GXL5Z gradlew connectedDebugAndroidTest`：
    `Starting 4 tests ... 4/4 completed (0 skipped) (0 failed)`，BUILD SUCCESSFUL。
  - 通过项：`onlyTheLatestDestinationStartsWithinTheWindow`、`reopeningSearchCancelsThePendingStart`、
    `enablingDemoCancelsThePendingStart`、`aConsumedTokenCannotStartTwice`。
  - 真实导航集成：室内算路 KFC→开始导航，`[NAV] search closed; starting guide` 只出现一次，
    `[GUIDE] started addMap=false` 后心跳正常；退出后 600ms verify 正常，无二次启动。
- **状态：部分解决。** 生产 `NavStartWindowEffect` 的 320ms 窗口语义已在真机验证；
  完整“点按 A→B 改选”的 UI 流程未自动化，仍保留该缺口。
- 说明：这 4 条测试依赖 Compose `LaunchedEffect` 的取消语义，JVM 单测无法等价覆盖。

### 6.4 VA-N05 算路/选路请求归属（`fb896af`）

- 新增 `data/nav/PlanRequestOwner.kt`：单调 token（`begin`/`cancel`/`isCurrent`），纯 JVM 可测，不引入队列或状态机。
- `BaiduNavSource`：
  - `plan()` 先 `cancelPlan("new-request")` 再取新 token；旧 handler 用 `removeRequestByHandler` 取消（`runCatching`），同时取消 700ms 重试、清空 `pendingPlan/pendingPlanResult`；
  - SUCCESS / TO_NAVI / FAILED / CANCELED 分支先校验 token，迟到消息只记 `drop stale plan message`，不再写 `routeReady/route/status`；
  - 700ms 补抓与 queued plan 执行前都校验 token；
  - 被新请求取代的旧请求**不回调 false**（superseded 不是 failed），避免旧请求把新请求的状态改成“算路失败”；
  - `stop()` 调用 `cancelPlan("nav-stop")`，结束会话时丢弃在途算路；
  - `selectRoute` 的 `onSelectComplete` 校验 `_selectedRouteIndex == index`，慢回调不覆盖后一次选择。
- 测试：`PlanRequestOwnerTest` 3 条；累计 `testDebugUnitTest` **143 / 0 failures / 2 skipped**。
- 未证明：
  - `removeRequestByHandler` 是否真正终止 native 算路未验证（只按 9.0.2 AAR 的 `javap` 签名确认存在）；
  - 没有 instrumentation/真机覆盖 SUCCESS/TO_NAVI 乱序、旧 handler 迟到回调；
  - “取消旧请求不回调”要求 UI 由新请求的结果收尾，需真机确认不会停在“规划路线中…”。

### 6.5 VA-N06 guide 回调的复合更新与线程边界（`964ade6`）

- `update {}` 改为 `MutableStateFlow.update`（CAS 循环），并发回调不再用“读旧值→写新值”覆盖彼此的字段。
- `guideActive`、`guideManager`、`lastSpeed`、`lastLimit`、`currentRoad`、`remainLights` 加 `@Volatile`，SDK 线程读取可见。
- 新增 `guardedActive`：会话结束后（`!guideActive && guideManager == null`）丢弃迟到回调，避免 lane/灯/speed 把 `stop()` 刚清空的状态重新点亮；启动阶段 manager 已存在，回调仍放行。
- `onDayNightChanged` 改为 `mainHandler.post` + 活性检查，`MapSceneController` 不再从 SDK 线程直接调用。
- 未证明：无 JVM 覆盖（回调类型来自静态 SDK）；实际线程分布、是否曾发生字段丢失需要真机 `[CALLBACK]` 日志。

### 6.6 VA-N07 宿主销毁后的 detach（`964ade6`）

- `ON_DESTROY` 从“只 stop”改为 `stop()` + `detach()`。
- `detach()`：移除 lifecycle observer、清 `activity/lifecycleOwner`、`cancelPlan("detach")`、停心跳、清 `_guideView`、`_active=false`；若仍有 guide/manager 会先 `stop()`。
- 保留进程级导航 init（`initStarted/naviInited`），避免下次导航重新初始化；SDK 的静态入口不因 Activity 销毁而重置。
- 真机证据：SM-S9210 返回退出时 `ON_PAUSE → ON_STOP → ON_DESTROY → [DETACH] activity=MainActivity`，随后 `[MAPVIEW] destroy` 一次。
- 未证明：Activity 重建、进程重建下的内存保留链未测。

### 6.7 VA-N08 TTS 停止语义与网络取消（`964ade6`）

- `TtsPlayer` 记录当前 `okhttp3.Call`；`stop()` 取消 Call、stop/release `MediaPlayer`、清 `lastText`；`release()` 复用 `stop()`。
- 新增 `generation` 令牌：`speak()` 在 IO 返回后、写文件后、主线程播放前都校验；导航结束后旧响应不再播放。
- `CruiseScreen` 在 `navActive=false` 时调用 `tts.stop()`，把“导航结束”与音频终止绑定。
- 未证明：无 JVM 覆盖（MediaPlayer/真实网络）；锁屏、后台、快速进出导航的听感需真机。

### 6.8 VA-P04 MergedProvider 的终结边界（`b7e3124`）

- `SpeedLimitProvider` 增加默认 `close()`；`disconnect()` 保持“可重连”，`close()` 表示永久终结。
- `MergedBaiduProvider.close()`：置 `closed`、stop/disconnect 子 Provider、取消内部 `scope`；`connect/startCruise/updateLocation` 在 closed 后直接返回。
- `AppGraph.switchProvider()` 在替换旧 Provider 时调用 `old.close()`，旧的两个 `combine` collector 不再跨 AK 切换存活。
- 测试：`MergedBaiduProviderCloseTest` 1 条（disconnect 后仍合并；close 后不再合并；close 后 startCruise 不再下发）。
- 未证明：真实 AK 切换路径（设置页已无输入）与 heap 保留链未验证。

### 6.9 VA-P05 Horizon 连接回调的 socket 代际（`b7e3124`）

- 新增 `socketGeneration`；每次 `openSocketLocked()` 递增并创建带代际的 `SocketListener(generation)`。
- `onAuthenticated/onEvent/onClosed/onFailure` 先校验 `generation == socketGeneration`，旧连接的认证/事件/关闭不会清空或替换新快照。
- `stopCruise()` 也递增代际，已在队列中的旧回调立即失效。
- 未证明：无 WebSocket 集成测试；旧连接在途认证/消息跨重连的真实时序需真机日志。

### 6.10 VA-M03 退出搜索预览时取消预览路线（`b7e3124`，已验证）

- 新增 `BaiduNavSource.clearPreviewRoute()`：仅在无活动 guide 时执行；取消在途算路，清 `routePaths/routeTabs/selectedIndex/_state` 与状态文案。
- `CruiseScreen` 的搜索页 `onBack` 调用它；开始导航（`onStartNav`）不清，保证真实导航路线不被抹掉。
- 真机证据：SM-S9210 选 KFC 生成 34 点预览路线后按系统返回：`[ROUTE] clear preview route` + `plan cancelled: preview-cancelled`，截图确认蓝色路线消失、限速 30 保留、搜索关闭。
- 未证明：无 Compose 自动化；已开始导航时不应清理的路径未重复验证。

### 6.11 VA-S01 搜索异步出口（`b7e3124`）

- 新增 `disposed`（`AtomicBoolean`）：`onDispose` 先置位、递增 `searchSeq`、`removeCallbacksAndMessages(null)`，再销毁 `GeoCoder/PoiSearch/SuggestionSearch`。
- 空查询立即递增 `searchSeq` 并移除超时任务，旧查询回调不能再回填列表。
- 非空查询在 300ms 防抖**之前**递增序号，输入新词时旧结果立即失效。
- `publish/runCity/runSearch/finish/done` 全部检查 `disposed` 与序号。
- 未证明：无 Compose/UI 测试；百度 SDK 是否把旧响应派给新 listener 仍未核实（报告已列为 SDK 运行语义）。

### 6.12 VA-M02 双地图兼容性：先补证据，不下结论（`b7e3124`，暂缓）

- 在 `MapScreen` 增加 `[MAPVIEW] create/destroy/loaded id=...` 日志：
  - `destroyMapOnce()` 只在一次性 CAS 成功后记录；
  - `TextureMapView` 创建时记录；
  - `onMapLoaded` 记录首次加载。
- 这些日志用于报告 §10.6 建议的“20 次预览/导航循环”计数，不改变地图行为。
- 仍为“等待设备或真实道路验证”：尚未执行循环，也没有白屏/GL/内存结论。

### 6.13 VA-L02 灯时间戳缺失/未来值（`98947fd`，部分解决）

- `LampDynamicClient`：Baidu 未给 `timestamp` 时不再用手机 `now` 兜底，改为 `0L`（“龄期未知”）。
- `TrafficLightResolver.resolve()`：`timestampMs <= 0` 直接返回 null（隐藏灯）；`now` 早于时间戳超过 60s 视为不可信并隐藏；60s 内的小偏差仍按 0 龄处理。
- 测试：`TrafficLightResolverTest` +2（缺失时间戳、远未来时间戳）。
- 仍缺：不同方向条目各自的 timestamp 仍取首条；需原始响应/离线 fixture 才能定义方向级龄期，不在本轮编造。

### 6.14 VA-L03 导航灯的 HUD 时间锚点（`98947fd`）

- `NavUiState.NavTrafficLight` 增加 `receivedAtMs`；`BaiduNavSource` 回调时写入，`SimNavSource` 每帧写入。
- 新增 `navTrafficLightInfo()`：HUD 用 `receivedAtMs` 作为 `TrafficLightInfo.timestampMs`，不再在每次重组时取 `System.currentTimeMillis()`；`distanceM` 改为 0（仅作胶囊范围门控，不再是伪造的 100m）。
- 测试：`NavTrafficLightInfoTest` 3 条（锚点稳定、未知倒计时、空灯）。
- 仍缺：真实导航灯交付本身在当前设备上未达成（用户已接受缺失）；倒计时视觉稳定性需真机。

### 6.15 VA-F09 搜索页返回层级（`98947fd`）

- `NavSearchScreen` 增加 `BackHandler { onBack() }`：系统返回先关闭搜索/清预览路线，不再穿透到外层去收起地图而把搜索页留在原位。
- 真机证据：SM-S9210 打开搜索页后按系统返回，搜索关闭、地图保留；预览路线清理未测（未选点）。
- 未证明：与设置/演示叠加时的顺序、已选路线后的清理。

### 6.16 VA-F11 TTS 失败不再被去重（`98947fd`）

- `TtsPlayer.speak()` 不再在请求前写 `lastText`；只有 `MediaPlayer` 成功 `start()` 后才记录。
- 网络失败/解码失败/播放失败时保留可重试性；`stop()` 仍清空 `lastText`。
- 未证明：无 JVM 覆盖（MediaPlayer/真实网络）；联网恢复、后台语音（F03）仍是独立问题。

### 6.17 VA-F07 权限升级后的定位订阅（`aada233`）

- `MultiSourceLocationSource` 增加 `refreshRequests`（容量 1 的 SharedFlow）；`samples()` 内串行消费，重新执行 fused/gps/network 注册。
- `register()` 增加“已注册则跳过”，避免重复调用造成同一 provider 多个 listener。
- `LocationRepository.refreshPermissions()` 转发；`MainActivity` 在权限回调 granted 时调用（覆盖 coarse→fine 与首次授予）。
- 未证明：无 JVM 覆盖（LocationManager）；需真机验证“先拒绝精确定位→再授予”后 GPS/fused 是否开始产出。

### 6.18 VA-F03 后台/锁屏导航语音（`f9ece15`、`ed3c691`）

- 产品决策：导航切后台或锁屏后继续播报（已写入 `DECISIONS_AND_BOUNDARIES.md §2.8`、`PRODUCT_REQUIREMENTS.md §2.8`）。
- 新增 `NavSpeaker` 接口；`TtsPlayer` 实现它，仍用 application context。
- `BaiduNavSource.attachVoice()`：在自身 `voiceScope`（Main）观察 `_state`，`map(navVoiceMessage).distinctUntilChanged().collectLatest`；新指令先 `stop()` 旧音频再播报，不叠音。
- 指令文本抽成纯函数 `navVoiceMessage()/maneuverText()`；`CruiseScreen` 删除 Compose 驱动的 TTS effect、`collectAsStateWithLifecycle` 不再作为语音输入。
- `stop()` 在导航结束时停止播报；`detach()` 取消 voice job 并停音频。
- 锁屏可用性：`TtsPlayer.speak()` 在请求+启动播放期间持有 30s `PARTIAL_WAKE_LOCK`，`MediaPlayer.setWakeMode(PARTIAL)` 覆盖播放尾段；清单增加 `WAKE_LOCK` 权限。
- 测试：`NavVoiceTextTest` 5 条（到达/偏航/转向文案/空闲/转向词）。
- 未证明：无真机听感；锁屏/后台、开关切换、退出导航停止四项均未验证；Doze/厂商后台策略下的 MiMo 可用性未测。
- 遗留：播报仍按导航状态变化触发，未做距离阈值去抖；转向距离频繁变化时可能频繁打断/重播，需真机听感后再决定是否加阈值策略（不在本轮擅自改产品节奏）。

### 6.19 VA-N04 延迟导航命令的会话归属（`bec0593`，补全）

- `BaiduNavSource` 增加 `guideSession`；`startGuide` 成功建立 guide 时递增。
- `setFullView(false)` 的 250ms `pinNaviView` 任务捕获 session，执行时要求 `session == guideSession && guideActive`。
- `stop()` 的 600ms `restoreCruiseScene("verify")` 捕获 session，新 guide 启动后旧 verify 不再把新会话恢复成巡航场景。
- `startWhenLaidOut` 原本已用 `_guideView.value === view` 做身份校验，未改。
- 真机证据：SM-S9210 完成一次 KFC 导航启动/退出，`[GUIDE] started` 仅一次，退出后 `restore(pre-destroy/post-destroy/verify)` 正常。
- 未证明：无 JVM 覆盖；250ms/600ms 跨会话时序未做压力测试。

### 6.20 VA-F08 总览意图优先于启动相机（`bec0593`，已验证）

- `navFullView` 从 `CruiseScreen` 经 `MapTransitionLayer → MapLayerHost → MapLayer → LiveBaiduMap` 传入。
- 1.2s 启动相机任务在写入前读取 `rememberUpdatedState(navFullView)`：若用户在窗口内点了“总览”，记录 `[CAM] skip start camera: overview active` 并放弃本次写入，不再把地图拉回驾驶视角。
- 不改变 SDK 相机所有权；若 SDK 本身覆盖 App 写入，仍需真机确认。
- 真机证据：SM-S9210 13:42:49.456 `fullView=true`，13:42:50.005 `[CAM] skip start camera: overview active`；HUD 截图显示“取消总览”且全程路线可见。
- 未证明：无 JVM/Compose 自动化；SDK 后续是否再次覆盖相机未长时观察。

### 6.21 VA-I03 区间缺速度时隐藏平均（`7419b76`，Q-24）

- `IntervalSnapshot` 增加 `validSpeedS` 与 `speedCoverage`；`IntervalEngine.advance` 增加 `hasSpeed` 参数，缺速度时不计里程、不计有效时间，但仍计 elapsed。
- `IntervalEngine.hasReliableAverage()`：`INSIDE && elapsed>0 && coverage >= 70%`；`CruiseUiState.intervalAvgVisible` 控制平均圆盘显隐，区间状态/剩余距离不受影响。
- `BaiduCruiseProvider` 传入 `gps.hasSpeed`；`IntervalTracker` 两个累计分支同步维护 `validSpeedS`。
- 测试：`IntervalEngineTest` +2（缺速度不计有效时间、覆盖率阈值）。
- 未证明：70% 阈值是产品口径的实现默认值，需真实区间路测校准；无真机 UI 验证。

### 6.22 VA-E03 旧 directAk 的重置入口（`7419b76`，Q-25）

- 保留已保存 AK，不自动清空；`SettingsRepository.resetDirectAk()` 删除 noBackup 的 `direct_ak`，回退 `BuildConfig.HORIZON_AK`。
- 设置 → 关于 增加“重置巡航 AK 为内置”，带确认对话框；`CruiseViewModel.resetDirectAk()` 下发。
- 真机证据：SM-S9210 设置页显示 2.9.3 与“重置巡航 AK 为内置”，点击弹出确认框（取消未执行）。
- 真机证据：SM-S9210 执行“重置”→确认后无崩溃，返回地图仍显示限速 30（内置 AK 路径可用）。
- 未证明：保存过不同 AK 的设备上，重置后是否立即切回 BuildConfig AK。

### 6.23 VA-E01 退役网关清理（`7419b76`，Q-26，部分解决）

- 删除 `GatewayApi`、`GatewayDtos`、`RemoteProvider` 及 22 条网关测试。
- 保留 `GatewaySettingsMigration`（旧 `ak`/mode 迁移）与兼容设置字段；无 AK 占位改为 `NoOpProvider`。
- 测试数量由 154 降为 137，减少的是退役路径覆盖，不是高风险链路。
- 仍保留：`AppSettings.gatewayUrl/gatewayToken/providerMode` 与迁移测试，属于升级兼容，不再有活动实现。

### 6.24 NEW-01 导航播报节点（`7419b76`，Q-27）

- `NavVoiceCue` 用 `key = turn|maneuver|road|node` 去重；节点 1000/500/300/100/50m；>1000m 不播距离；到达/偏航仍即时。
- `BaiduNavSource` 改为 `map(::navVoiceCue).distinctUntilChanged()`，同一路口同节点只播一次。
- 测试：`NavVoiceTextTest` 更新为 7 条（节点、节点内距离变化不重复、远距离静默、到达/偏航、转向词）。
- 未证明：真机听感、前后节点衔接、与 SDK 回调频率的关系。

### 6.25 VA-G02 缺精度不得判 GOOD（`7419b76`，Q-28）

- `LocationQuality.tierOf()`：`accuracyOf` 为 null 直接 APPROXIMATE；删除“非 NETWORK 默认 30m”假设；`canShowSpeed` 的 fallback 改为必须存在 accuracy。
- 测试：`LocationQualityTest` +1（缺精度：可显示地图、不可喂道路数据、不可显示速度）。
- 仍缺：缺航向（bearing）仍上传 0°，未纳入本次决策；目标机缺字段频率未统计。

### 6.26 VA-O04 搜索排序（`850d91a`，Q-21）

- 新增 `SearchRanking`：T0 名称完全匹配、T1 名称包含完整查询、T2 查询包含名称、T3 类别/模糊；同层按距离升序，未知距离最后，上限 30。
- `NavSearchScreen` 的 `remoteFirst` 启发式被替换；本地/全国结果先按 uid 去重，再统一排序；城市兜底同样走 `SearchRanking`。
- 测试：`SearchRankingTest` 6 条（跨城精确优先、类别距离、完整匹配优先、未知距离、去重、上限）。
- 真机证据：SM-S9210 搜“KFC”，结果距离为 179m → 860m → 2.5km → 2.7km → 2.9km，同层距离排序生效。
- 未证明：健身房类目、跨城精确目的地回放；排序质量需用户进一步搜索确认。

### 6.27 VA-M01 地图一次性销毁验收（`930784b`，已验证）

- SM-S9210 三个 TextureMapView 生命周期：`create id=194893841 → loaded`，导航期 `create id=72774680`、`create id=267194978`，分别 `destroy` 一次；应用 `ON_DESTROY` 后原始 view `destroy id=194893841` 一次。
- 未出现同一 id 二次 destroy；`[MAPVIEW]` 日志可用于后续 20 次循环计数。
- 未证明：M02 双引擎兼容性与 20 次循环仍未做（保持暂缓）。

## 7. 全量 VA 索引（59 条）

| VA | 原报告标题 | 原判 | 当前状态 | 版本/提交 | 说明 |
|---|---|---|---|---|---|
| VA-N01 | 初始化失败后的请求可能永久等待 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 57452d5 | init 失败/同步异常复位 initStarted、naviInited、pendingPlan，并回调 pendingPlanResult(false)；下一次显式 attach/plan 可重试，不做自动无限重试。SDK 重初始化语义需真机。 |
| VA-N02 | guide创建失败缺少场景回滚 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 57452d5 | startGuide 失败统一 failGuideStart()：恢复显示开关/巡航场景、清 App 侧 View/active 标记；不盲调部分初始化 manager 的完整生命周期。SDK onCreate 失败语义需真机。 |
| VA-N03 | 停止链前序异常会跳过最终destroy | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 57452d5 | stop 保留 manager 句柄直到最终 onDestroy；onPause/onStop/onDestroy 分别 runCatching；removeNaviListener；空 manager 也执行共享场景恢复。静态 SDK 无法 JVM 单测，需真机异常注入。 |
| VA-N04 | 旧延迟命令可作用于新导航场景 | B/P1 | 代码已修改，等待验证 | post-2.9.2 / 57452d5, bec0593 | `guideSession` 绑定 250ms pin 与 600ms verify；新 guide 使旧延迟任务失效。startWhenLaidOut 原有 view 身份校验。需真机验证跨会话时序。 |
| VA-N05 | 算路和选路完成结果缺少请求归属 | B/P1 | 代码已修改，等待验证 | post-2.9.2 / fb896af | `PlanRequestOwner` token + `removeRequestByHandler` + 700ms 补抓/queued plan 归属 + select 回调校验；3 条 JVM 测试。SDK 取消语义与乱序时序需真机。 |
| VA-N06 | guide回调的状态复合更新与线程边界不完整 | B/P1 | 代码已修改，等待验证 | post-2.9.2 / 964ade6 | `StateFlow.update` 原子复合更新；关键字段 `@Volatile`；`guardedActive` 丢弃会话结束后的迟到回调；日夜改主线程。无 JVM 覆盖，线程分布需真机。 |
| VA-N07 | 宿主销毁后缺少显式detach边界 | B/P2 | 代码已修改，等待验证 | post-2.9.2 / 964ade6 | `ON_DESTROY` 增加 `detach()`：移除 observer、清 activity/lifecycleOwner、取消在途算路、停心跳、清 guideView。保留进程级 init。需真机重建验证。 |
| VA-N08 | TTS停止语义与网络取消未绑定导航结束 | B/P2 | 代码已修改，等待验证 | post-2.9.2 / 964ade6 | TTS 记录 activeCall；`stop()` 取消 Call + stop/release player + 清 lastText；generation 阻止旧响应播放；`navActive=false` 触发 stop。无 JVM 覆盖。 |
| VA-N09 | 导航仲裁状态未作为combine输入 | A/P2 | 代码已修改，等待验证 | post-2.9.2 / 930784b | CruiseViewModel 把 _navActive 纳入 combine；需静止/无新定位场景真机。 |
| VA-M01 | 同一TextureMapView有两个销毁所有者 | A/P1 | 已验证解决 | post-2.9.2 / 930784b | 一次性 destroy 标记；SM-S9210 三个 view 各 create/destroy 1:1（含 ON_DESTROY），无双重销毁。 |
| VA-M02 | 双地图预览与共享native引擎的实际兼容性 | C/P2 | 暂缓处理 | post-2.9.2 / b7e3124 | 已加 `[MAPVIEW] create/destroy/loaded` 日志用于 20 次循环计数；未执行循环。按用户 2026-11-20 决定暂缓。 |
| VA-M03 | 退出搜索预览不等于取消预览路线 | A/P2 | 已验证解决 | post-2.9.2 / b7e3124 | SM-S9210：预览 34 点路线后返回，日志 clear preview route + plan cancelled，路线消失、限速/地图保留。 |
| VA-M04 | 定位失效阻断Polyline删除并保留旧位置Marker | A/P2 | 代码已修改，等待验证 | post-2.9.2 / 930784b | MapScreen 先同步路线再处理定位早退，删旧 Marker/Polyline；需关闭 GPS/隧道真机。 |
| VA-S01 | 搜索序号和销毁没有覆盖全部异步出口 | B/P2 | 代码已修改，等待验证 | post-2.9.2 / b7e3124 | `disposed` + 空查询/输入即失效 + onDispose 移除超时并销毁前置位；所有异步出口校验。SDK 旧响应派发语义仍需运行验证。 |
| VA-P01 | HTTP旧道路与轨迹缺少完整失效语义 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, 5290ed6, a33f1e7 | B1/B2 完成 start/stop、空样本、超 5s、网络取消与迟到响应拒收；B3 新增 5 条 Provider 生命周期测试覆盖 stop 后迟到响应、stop→restart、短定位中断、显式 reset、字段保持。未真机。 |
| VA-P02 | 取消HTTP协程不阻止在途同步请求回写 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6, a33f1e7 | 真实 OkHttp Call 取消 + run/data generation；B3 用可控 FakeApi 验证“取消/停止后响应仍返回”与 restart 旧响应不覆盖新会话。 |
| VA-P03 | HTTP响应与GPS重算的读改写可能互相覆盖 | B/P1 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6, a33f1e7 | roadLock 串行化 HTTP 提交与 GPS 重算；B3 测试覆盖 GPS 重算后 cameraSpeedLimit/intervalSpeedLimit 不丢失。仍缺多并发 instrumentation 压力测试。 |
| VA-P04 | MergedProvider内部collector没有明确终结边界 | B/P3 | 代码已修改，等待验证 | post-2.9.2 / b7e3124 | `close()` 终止 collector scope，`disconnect()` 保持可重连；AppGraph 替换 Provider 时 close；1 条 JVM 测试。真实 AK 切换/heap 未验证。 |
| VA-P05 | Horizon连接回调未核对socket代际 | B/P1 | 代码已修改，等待验证 | post-2.9.2 / b7e3124 | `socketGeneration` + 每 socket 独立 listener；认证/事件/关闭/失败均校验代际；stop 也递增。无 WS 测试，需真机重连日志。 |
| VA-D01 | 当前路限速、点位限速和区间限速共用字段 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6, a33f1e7 | 道路/摄像头/区间限速三字段独立；B3 增加失效源不得贡献限速、摄像头、timestamp、confidence 的守卫与测试。HUD/胶囊静态接线已核对，真机 UI 未验证。 |
| VA-D02 | 跨源拼装没有对象和字段新鲜度一致性 | A/P0 | 部分解决 | post-2.9.2 / 5290ed6, a33f1e7 | B3 进一步统一 identitySource、cameraSource、intervalSource，失效源不再混用字段；但真实按字段独立时间戳/新鲜度、route_id/linkId 语义归一化仍未建立，故仍为部分解决。 |
| VA-D03 | Horizon非测速摄像头可遮掉HTTP测速提醒 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, a33f1e7 | 非测速 Horizon 列表不再遮蔽 HTTP 测速提醒；B3 又加入“失效源不得贡献字段”的守卫，触及同一合并器。仍未真机。 |
| VA-C01 | HTTP附近摄像头被解释成前方摄像头 | A/P0 | 暂缓处理 | post-2.9.2 / 0f21dc6 | 采集格式 v1 + debug-only `camera-trace.jsonl` + 离线分析脚本已交付；**前向过滤未实现**。用户 2026-11-20 决定暂缓路测，恢复后按格式 §4 采集即可。 |
| VA-I01 | 正常HTTP刷新覆盖整段区间累计 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, a33f1e7 | HTTP 刷新按端点身份保留区间累计；startCruise 清空上一行程。B3 新增生命周期测试覆盖迟到响应、restart、短时保持和显式失效。仍缺真实跨 30s 刷新路测。 |
| VA-I02 | 起终点未配对且跨link长度公式错误 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 57452d5 | 起终点按“最近起点 + 其后最近终点”配对；同 link 用 offset 差，跨 link 用 end.distance - start.distance 线性近似，删除错误的距离求和。新增 2 条测试。弯路/多区间/真实端点语义仍需路测。 |
| VA-I03 | 区间积分把缺速度/缺测时段当成可计算观测 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 7419b76 | Q-24：记录 validSpeedS；覆盖率<70% 隐藏平均，缺测不计里程/有效时间。+2 测试。阈值需路测校准。 |
| VA-I04 | NONE配合区间终点被显示为0m后进入区间 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b, 5290ed6, 57452d5 | 区间文案由 phase 驱动；phase=NONE 不再显示“进入区间 0m”。B3 区间字段拆分后图标/文案一致性仍需真机。 |
| VA-I05 | 最近普通摄像头可隐藏活动区间 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, 5290ed6, 57452d5 | 活动区间不再依赖最近摄像头类型；平均判定改用 intervalSpeedLimit。B3 起跨 link 长度改为距离差。仍需真机视觉与路测。 |
| VA-L01 | 灯候选和缓存不足以证明属于眼前路口 | D/P0 | 尚未开始 | — | 先取证：需 static/dynamic 原始候选、路口视频与 link/方向。 |
| VA-L02 | 缺失或不一致时间戳使巡航灯无法可靠判龄 | B/P1 | 部分解决 | post-2.9.2 / 98947fd | 缺失/远未来时间戳不再用本地 now 兜底，Resolve 直接隐藏；+2 测试。不同方向各自 timestamp 仍取首条，需原始响应。 |
| VA-L03 | 导航灯在HUD重组时重建时间锚点与固定距离 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 98947fd | `NavTrafficLight.receivedAtMs` 作为稳定锚点；HUD 不再每次重组取 now，距离改为 0 门控值；+3 测试。真实灯交付/视觉需真机。 |
| VA-G01 | 位置GOOD与道路匹配置信度之间缺少第二道校验 | D/P0 | 尚未开始 | — | 先取证：需原始 path/link/probability/dir/elevated 与真实道路。 |
| VA-G02 | 缺失航向/精度被默认数值掩盖 | B/P1 | 代码已修改，等待验证 | post-2.9.2 / 7419b76 | Q-28：缺 accuracy 一律 APPROXIMATE；删除 30m 默认。+1 测试。缺 bearing 未处理。 |
| VA-G03 | 旧定位重发被赋新时间，匹配回包龄期不等于采样龄期 | B/P1 | 代码已修改，等待验证 | 16797e8 | `HorizonLocStamp` 保留采样时间，超 60s/未来 5s 拒绝；envelope ts 仍为发送时间；6 条测试。服务端时钟假设需真实道路日志。 |
| VA-F01 | 重新搜索后返回会恢复旧pendingStart并启动新目的地 | A/P0 | 部分解决 | post-2.9.2 / 5290ed6, a33f1e7, 0f21dc6, 16797e8；SM-S9210 4/4 | `NavStartGate.consume(token,canStart)` 在边界再次检查搜索/live，拒绝时永久失效 token；新增 JVM 测试。手动 320ms 点按仍未自动化，故保持部分解决。 |
| VA-F02 | 启动等待内开启演示造成真实导航/演示双有效 | A/P0 | 部分解决 | post-2.9.2 / 5290ed6, a33f1e7, 0f21dc6, 16797e8；SM-S9210 4/4 | 新增 `NavModePolicy`，真实导航激活自动清 demo、真实 active 时拒绝开启 demo；模拟 job 仅在 `demo && !navActive` 运行；4 条 JVM 测试。手动 1.2s 点按仍待快检。 |
| VA-F03 | Activity停止收集UI状态后MiMo没有新导航输入 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / f9ece15, ed3c691 | 语音改由 `BaiduNavSource` 观察状态驱动，application context + `NavSpeaker`；UI 不再触发。+5 纯函数测试。锁屏/后台/退出停止需真机。 |
| VA-F04 | 偏航成功未显式同步App路线几何 | B/P0 | 尚未开始 | — | 先取证：需 SDK 偏航回调序列与 route hash。 |
| VA-F05 | 第二次导航相同首值被旧去重缓存吞掉 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | BaiduNavSource.stop() 重置 lastSpeed/lastLimit；需第二次导航真机。 |
| VA-F06 | GPS样本停止时通知不随速度能力过期 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | CruiseService 通知改为 latest + status 组合；需锁屏/停止 GPS 真机。 |
| VA-F07 | 粗定位升级精确定位后旧订阅不补注册 | B/P2 | 代码已修改，等待验证 | post-2.9.2 / aada233 | 权限回调触发 `refreshPermissions()`，flow 内补注册 fused/gps；已注册 provider 跳过。需真机 coarse→fine 验证。 |
| VA-F08 | 早期总览指令被较早排队的启动相机任务覆盖 | B/P2 | 已验证解决 | post-2.9.2 / bec0593 | SM-S9210 在 1.2s 内点总览：`fullView=true` 后 `[CAM] skip start camera: overview active`，HUD 保持“取消总览”。 |
| VA-F09 | 搜索页内返回与系统返回处理不同层级 | A/P2 | 代码已修改，等待验证 | post-2.9.2 / 98947fd | `NavSearchScreen` 增加 `BackHandler`，系统返回先关搜索/清预览路线。无 UI 测试。 |
| VA-F10 | guide布局启动任务未核对宿主RESUMED | C/P1 | 代码已修改，等待验证 | 16797e8 | `GuideStartGate` 在 onStart/onResume 前要求宿主 RESUMED；非 RESUMED/布局超时走 abort，不推进 SDK 生命周期；4 条 JVM 测试。真机后台切出快检。 |
| VA-F11 | 联网恢复不等于搜索和语音恢复，TTS失败也被去重 | B/P2 | 代码已修改，等待验证 | post-2.9.2 / 98947fd | `lastText` 仅在播放成功后记录，失败可重试；联网/后台语音未绑定。无 JVM 覆盖。 |
| VA-E01 | 退役网关与实验入口仍增加维护成本 | A/P3 | 部分解决 | post-2.9.2 / 7419b76 | Q-26：删除网关实现与 22 条测试；保留迁移与兼容字段；NoOpProvider 占位。 |
| VA-E02 | 测试覆盖与高风险运行链不匹配 | A/P3 | 部分解决 | post-2.9.2 / 930784b, 5290ed6, a33f1e7, 57452d5, B4, B5 | B3 后 134 条；B4 新增 `CameraTraceJsonTest` 6、`PlanRequestOwnerTest` 3、`MergedBaiduProviderCloseTest` 1、`TrafficLightResolverTest` +2、`NavTrafficLightInfoTest` 3、`NavVoiceTextTest` 7、`IntervalEngineTest` +2、`LocationQualityTest` +1；网关 22 条随 E01 删除、`SearchRankingTest` +6；B5 新增 F10 4、F01 1、F02 4、G03 6，累计 **166/0/2**；4 条 instrumentation（SM-S9210 4/4 通过）；F09/F11 等 UI/音频项无 JVM 覆盖。Compose/SDK 回调仍未形成可执行回归。 |
| VA-E03 | 旧directAk可覆盖新构建默认而缺少可见修正入口 | B/P2 | 代码已修改，等待验证 | post-2.9.2 / 7419b76 | Q-25：保留旧 AK；设置→关于新增重置入口（确认框），删除 noBackup 键回退 BuildConfig。需真机确认切源。 |
| VA-O01 | 导航退出仍有图层、图钉、配色或比例尺残留 | C/P1 | 暂缓处理 | — | 用户已记录现象；根因未核，需图层来源/返回值/时序证据。 |
| VA-O02 | 同进程第二次导航严重卡顿 | C/P1 | 暂缓处理 | — | 用户已记录现象；需第一/第二次 heap/GPU/帧时间对照。 |
| VA-O03 | 导航显示开关与默认比例尺未达到用户预期 | C/P2 | 暂缓处理 | — | 部分结果用户已接受；当前不作为数据链首批。 |
| VA-O04 | 搜索排序的近处优先未符合用户反馈 | C/P2 | 代码已修改，等待验证 | post-2.9.2 / 850d91a | Q-21：相关度分层（T0–T3）+ 层内距离；跨城精确仍优先；+6 测试。需真机回放“健身房/充电”。 |
| VA-R01 | 撤回“双View必然错误，应直接合并地图” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R02 | 撤回“所有不可用定位都立即清空道路数据” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R03 | 撤回“必须完整sessionId状态机/SDK无取消只能排队” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R04 | 撤回“600ms verify就是所有第二次卡顿的根因” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R05 | 撤回“TTS每次导航永久泄漏一只player/就是卡顿主因” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R06 | 收紧“无scope.cancel必然永久泄漏”及disconnect直接永久取消建议 | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R07 | 排除“没有manager/active=false就代表共享场景已经干净” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |

## 8. 未处理 / 待决策 / 待验证（摘要）

- **暂缓（设备/道路）**：VA-C01（采集器已交付）、VA-F01/F02（测试已编译、设备拒绝启动测试 Activity）、VA-M02（证据日志已加）、VA-O01/O02。
- **下一批重点**：2.9.3 验收（§12）；VA-G01/G03、VA-F04/F10、VA-L01 继续等原始数据/真机证据。C01/F01/F02/M02/O01/O02/O03 按设备/道路条件暂缓。
- **仍需真机/道路**：B1/B2/B3 所有“代码已修改，等待验证”项；VA-O01/O02；VA-C01、I02、L01、G01/G02/G03、F04/F07/F08/F10。
- **等待产品决策**：无（O04 已决策实施）。
- **暂缓/已接受**：VA-O03（用户接受现状）；其余见上一条。
- **已撤回**：VA-R01–R07。

## 9. 新问题

- B3 未新增 VA 编号。
- B4 未新增 VA 编号；新增两项工程事实：
  - debug 构建会写 `diag/camera-trace.jsonl`（C01），文件可经诊断页分享；
  - `androidTest` 基建已建立（Compose UI test + AndroidJUnitRunner）。早期 MIUI `M2012K11AC` 曾拦截 instrumentation 启动 `ComponentActivity`；2026-11-20 起 SM-S9210 已 4/4 通过，MIUI 仅作历史记录。
- 实现备注：
  - `intervalSpeedLimit` 仍按最近的区间起/终点相机取值，缺少真正 section ID；跨 link/多区间需路测。
  - `VA-N04` 仅补了 600ms verify 的 `guideActive` 守卫；旧 pin/fullView 延迟任务未做完整归属治理。
  - Provider 生命周期测试是 JVM 可控时序，不替代真机网络、SDK 回调和功耗/性能验证。
  - `CruiseRoadApi` 接口、`scope/nowMs/pollIntervalMs` 注入仅作测试接缝，生产默认行为不变。

## 10. 下次核对清单

- [ ] 对照总报告检查 59 行索引未被遗漏或重复。
- [ ] 给 B3 的 I02/N01–N03 补真机异常注入和跨 link 区间路测；没有证据前保持“代码已修改，等待验证”。
- [x] 设计 VA-C01 的原始 camera_list 采集格式（v1 已落地，见 `VA_C01_CAMERA_CAPTURE_FORMAT.md`；过滤仍待真实数据）。
- [ ] 为 F01/F02 增加 Compose UI 自动操作或至少真机 320ms 窗口验证。
- [ ] 每次提交后更新对应 VA 的 commit、测试与缺口；发版前区分“代码改好”和“主症状消失”。

## 11. 剩余 VA 全面评估（2026-11-20，HEAD 之后）

> 范围：59 条中除“已撤回 7”外的全部记录。结论按“证据是否足以独立实施”分类，不按编号顺序。原始审查报告未修改。

### 11.1 尚未开始（3 条）

| VA | 当前证据 | 实施价值/风险 | 前置条件 | 本轮决定 |
|---|---|---|---|---|
| VA-L01 灯候选/路口身份 | 代码只能证明候选选择逻辑；缺 static/dynamic 原始 link、每方向 timestamp、路口视频 | 高（错路口灯会误导通行），但无原始数据时任何“归属规则”都是猜 | 原始灯响应 + 路口录像 + link/方向 | 暂缓（数据） |
| VA-G01 绑路置信度 | 代码确认 confidence 未参与展示门控；缺 path/link/probability/dir/elevated 与真实道路 | 高（主辅路/匝道误绑），阈值无依据 | 原始匹配回包 + 道路对照 | 暂缓（数据） |
| VA-F04 偏航几何 | 代码确认 `onYawingSuccess` 只清 reroute；缺 SDK 是否复用原 plan Handler/route hash | P0 但需先取证；直接改折线可能和 SDK 新线冲突 | 偏航回调序列 + route hash | 暂缓（证据） |

### 11.2 部分解决（6 条）

| VA | 已完成 | 仍缺 | 本轮决定 |
|---|---|---|---|
| VA-D02 跨源字段新鲜度 | 失效源不贡献字段；identity/camera/interval 来源统一 | 按字段独立 timestamp、route_id/linkId 语义归一化；需源冲突真实样本 | 暂缓（数据） |
| VA-E01 退役网关 | 网关实现与 22 条测试已删；NoOpProvider 占位 | 迁移与兼容设置字段仍保留（有意） | 已部分解决 |
| VA-L02 灯时间戳 | 缺失/远未来时间戳隐藏；+2 测试 | 不同方向各自 timestamp 仍取首条；需原始响应 | 暂缓（数据） |
| VA-E02 测试覆盖 | **175 JVM 测试**（B6 新增 9：服务降级/脱敏/空配置/鉴权退避）；4 条 instrumentation 在 SM-S9210 4/4 通过 | Compose/SDK 回调无可执行回归；完整点按流程未自动化 | 持续补测，不单独立项 |
| VA-F01 导航启动窗口 | 320ms 启动门、token 边界无效化与 instrumentation 4/4；新增 JVM 测试 | 手动 320ms 内改选未做 | 部分解决；真机快检 |
| VA-F02 1.2s 内点总览 | F08 室内已验证；新增 NavModePolicy 真实/演示互斥 JVM 测试 | 手动 1.2s 连点未做 | 部分解决；真机快检 |

### 11.3 等待产品决策（0 条）

- 无。O04 已于 2026-11-20 决策并实施（§6.26）。

> I03、E01、E03、G02 已于 2026-11-20 关闭决策并实施；见 §6.21–§6.25。

### 11.4 暂缓（5 条，设备/道路）

`C01`（采集器已交付）、`M02`（证据日志已加）、`O01/O02`、`O03`（用户接受现状）。F01/F02 为部分解决，见 §11.2。

### 11.5 新发现的技术债（不属于原 59 条）

| 编号 | 问题 | 证据/影响 | 建议 |
|---|---|---|---|
| NEW-01 | 导航播报节奏无距离阈值去抖 | F03 改为状态驱动后，转向距离变化会触发新文案并停止旧音频；可能频繁打断 | **已实施（`7419b76`，Q-27）：1000/500/300/100/50m 节点去重** |
| NEW-02 | B1–B4 曾未 bump versionCode，`dist` 曾为 2.9.2 | 代码状态只能靠 commit 区分；设备装错包会验错版本 | **已关闭（2026-11-22）：`dist/` 已递进为 2.9.4(36)，SHA-256 已登记** |
| NEW-03 | instrumentation 依赖设备允许后台启动测试 Activity | 早期 MIUI 拦截已由 SM-S9210 取代；当前 4/4 通过，但仍依赖真机 | 保留三星设备执行；MIUI 仅作历史记录 |
| NEW-04 | 延迟任务 token 逻辑分散（`PlanRequestOwner`、`guideSession`、`NavStartGate`） | 维护时容易漏一处；当前各自局部正确 | E01 类清理时再评估是否抽公共小工具，不为统一而重构 |
| NEW-05 | 百度导航库 `libapp_BaiduNaviApplib.so` 仅 4 KB ELF 对齐，Android 16 显示 16 KB 兼容性警告 | 2.9.2/2.9.3 该库 SHA-256 相同（非 2.9.3 引入）；非调试包加 `pageSizeCompat` 后不再弹框，调试包仍显示开发者警告；设备 PAGE_SIZE=4096 | 保留 `pageSizeCompat`；调试包可点“不再显示”或另出 preview；真正修复等百度 SDK；`tools/check_16kb_alignment.py` 监控 |

### 11.6 产品/迁移待确认

- 无。Q-21 已由 O04 实施（§6.26），不再列为待决。

> Q-24、Q-25、Q-26、Q-27、Q-28 已于 2026-11-20 决策并实施；保留在 `OPEN_QUESTIONS.md` 作为历史记录。


## 12. 2.9.3 (35) 发布候选与验收（2026-11-20）

### 12.1 版本与产物

- `versionCode 35 / versionName 2.9.3`；**2.10.0 跳过**，后续版本不得使用该号。
- **2.9.3 封版产物（历史）**：当时 `dist/Velora-preview-debug.apk` 为 2.9.3(35)，SHA-256 `0a4f7ab8bceed2cd1ef03efaf9f0276fb515f98a202a04d175e552de81ad2768`；现已被 2.9.4(36) 替换，见 §18.6。
- 候选包含 B1–B4 全部代码；33 项仍待验证，M01/M03/F08 已验证，6 项部分解决。

### 12.2 设备状态

- 三星 Galaxy S24（SM-S9210 / Android 16）已授权 adb（`RFCX91GXL5Z`）。
- 2026-11-20 13:27 起完成 2.9.3 安装、室内手工验收与 instrumentation 4/4。
- 2026-11-22 14:52 完成原地复测：MAP-02/MAP-05 通过；MAP-01 确认为 SDK 边界；APK 已替换 `dist/`。

### 12.3 室内可验收（不路测）

- 安装/冷启动/权限拒绝与 coarse→fine 升级（F07/Q28）。
- 地图展开/收起循环、`[MAPVIEW] create/destroy` 计数（M01/M02）。
- 搜索“健身房/充电”排序、预览→系统返回、旧结果不回填（O04/F09/M03/S01）。
- 设置→关于“重置巡航 AK 为内置”（E03）。
- 若室内可算路：导航启动/退出 ×3、A→B 320ms 改选、1.2s 内点总览（F01/F02/N04/F08）。

### 12.4 必须路测

- 后台/锁屏 TTS 持续播报与退出即停（F03/N08/Q27）。
- 区间平均覆盖率隐藏（I03/Q24）。
- 灯/路口、偏航重算、20 次地图循环（L01/L02/F04/M02/O01/O02）。

### 12.5 完成标准

- 每个验收项更新对应 VA 状态；未执行/未通过保持“代码已修改”或“暂缓”。
- 2.9.3 已按分级剪枝封版：`dist/` 当时已替换、README 已同步、tag `v2.9.3` 已打；后续 2.9.4 再次替换 `dist/`。MAP-01 作为 SDK 边界保留，不再做 TextureMapView 重建。


### 12.6 2026-11-20 室内验收记录（历史；后续复测见 §16/§17）

- **安装/启动**：2.9.3(35) 安装成功，冷启动无 FATAL；定位可用（室内网络/融合定位）。
- **地图**：点击右上角地图展开成功；`[MAPVIEW] create id=...` / `loaded id=...` 各一次，无白屏/崩溃。
- **设置**：版本显示 2.9.3；“重置巡航 AK 为内置”入口与确认框可见，随后执行重置（见 E03）。
- **搜索**：KFC 结果距离顺序 179m → 860m → 2.5km → 2.7km → 2.9km，同层距离排序生效。
- **导航**：KFC → 开始导航；`guide onCreate → onStart → onResume → started` 一次；HUD 显示转向 222m/0km/h/2 分钟；退出后 HUD 消失，清理链 pre/post/verify 正常。
- **M03**：KFC 预览路线后系统返回，日志 `clear preview route` + `plan cancelled: preview-cancelled`，截图路线消失。
- **F08**：13:42:49 点“总览”，13:42:50 日志 `[CAM] skip start camera: overview active`；HUD 保持“取消总览”。
- **M01/N07**：三个地图 view 各 create/destroy 1:1；应用退出 `ON_DESTROY → DETACH → MAPVIEW destroy` 一次，无双重销毁。
- **E03**：执行“重置”确认后无崩溃，返回地图仍显示限速 30（内置 AK 生效）。
- **Instrumentation**：`NavStartWindowTest` 4/4 通过（SM-S9210，Android 16）。
- **第二次导航**：13:42 再次 KFC 导航成功启动/退出，无崩溃；驾驶中的长时卡顿未测（O02 暂缓）。
- **未覆盖**：健身房类目与跨城精确排序、320ms 内点按改选、后台/锁屏 TTS、区间平均、灯/偏航、20 次地图循环。


## 13. 16 KB 页大小兼容（NEW-05，2026-11-21）

### 13.1 2.9.2 与 2.9.3 对比（2026-11-21 补充）

| 项目 | 2.9.2 历史包（当时 `dist/`） | 2.9.3（13:25 候选，警告发生时） |
|---|---|---|
| 是否含 `libapp_BaiduNaviApplib.so` | 是 | 是 |
| 文件大小 | 32,693,128 B | 32,693,128 B |
| SHA-256 | `f5505eada46cb7a4fc1f42c4b045c66972fbbd090622f0822a181cf186958c85` | 同左 |
| ELF `PT_LOAD p_align` | `0x1000 / 0x1000 / 0x1000` | 同左 |
| zip 存储方式 | Stored，`zipalign -P 16` OK | 同左 |
| `extractNativeLibs` | false | false |
| 其他 5 个 arm64 库 | 全部 `0x4000`，哈希与 2.9.3 一致 | 同左 |
| 依赖来源 | `BaiduMapSDK_Map-Navi:9.0.2 → carnavi:9.0.2` | 同左 |
| 警告 | 用户反馈“正常” | 出现 16 KB 兼容性对话框 |

- **结论：2.9.3 没有引入该库的任何变化。** 6 个 arm64 原生库在两版中 SHA-256 全部相同；zip 方法、`extractNativeLibs`、依赖版本也相同。
- 警告出现时（11-20 13:25 构建）`compileSdk` 仍是 34，`pageSizeCompat` 尚未加入，因此 compileSdk/属性不是触发原因。
- 更可能的原因是**运行环境与安装历史**：2.9.2 未在同一台 Android 16 设备上启动过，或系统对话框此前已按安装/版本提示并被关闭；更新到 2.9.3 后重新触发。设备当前断开，无法读取 `firstInstallTime/lastUpdateTime` 进一步确认，先按“环境差异，非版本差异”记录，不写成已证明。
- 这解释了为什么 2.9.3 的库检查会失败，但“2.9.2 正常、2.9.3 警告”不能归因于 2.9.3 的 native 变更。
- **2026-11-21 用户接受该结论，16 KB 专项调查结束**；保留 `pageSizeCompat` 临时兼容，等百度 SDK 更新后再复验。

### 13.2 诊断

- 设备：SM-S9210 / Android 16 首次启动弹出“Android 应用兼容性 / 16 KB 对齐”对话框；`getconf PAGE_SIZE` 实测为 **4096**，即当前设备仍是 4 KB 页，警告是 Android 16 的预防性兼容提示，不是 16 KB 设备上的加载失败。
- APK zip：`zipalign -c -P 16` 全部 arm64 `.so` OK。
- ELF `PT_LOAD`：
  - `libBaiduMapSDK_base_v9_0_0.so`、`libBaiduMapSDK_map_for_navi_v9_0_0.so`、`libc++_shared.so`、`libdatastore_shared_counter.so`、`libtiny_magic.so` = `0x4000`（16 KB）；
  - `libapp_BaiduNaviApplib.so` = `0x1000`（4 KB），是唯一不达标库。
- 结论：不是打包配置问题，是百度预编译导航库自身对齐问题；对话框把同 APK 的库一并列出，但只有该库真正失败。

### 13.3 已实施的临时兼容

- `app/build.gradle`：`compileSdk 36`（targetSdk 仍 34）。
- `AndroidManifest.xml`：`android:pageSizeCompat="enabled"`（枚举值，不是布尔）。
- 新增 `tools/check_16kb_alignment.py`：扫描 APK 内 arm64 `.so` 的 `PT_LOAD p_align`，当前输出 1 个 4 KB 库并以退出码 1 提示。
- **2026-11-21 真机复验**：
  - 非调试包（`debuggable=false`，仍用 debug 签名，临时 `applicationIdSuffix=".compatcheck"` 保证无历史提示偏好）全新安装：启动**不再弹框**；可确认 `pageSizeCompat` 对非调试包生效，不是“不再显示”缓存。
  - 调试包（`debuggable=true`）全新安装：仍弹框，文案明确“由于当前正在测试的是可调试应用，因此系统会显示此警告”。这是 Android 16 对可调试应用的开发者提示，`pageSizeCompat` 不抑制；不是 2.9.3 回归。
  - 当前调试包如需日常使用，可点“不再显示”，或另出非调试 preview 包；是否新增 preview 变体待定。
- 仍未证明：16 KB 页设备上的实际加载/导航稳定性（当前设备 PAGE_SIZE=4096）。

### 13.4 真正修复的前置条件

- 百度发布 16 KB 对齐的 `libapp_BaiduNaviApplib.so`（更新日志称导航 SDK v7.2.5 已适配，但 Maven 9.0.2 内的库仍是 4 KB；不能仅凭日志宣称已修复）。
- 升级后用 `tools/check_16kb_alignment.py` 确认全部 OK，再移除 `pageSizeCompat` 并做真机回归。


## 14. Lint 清理（2026-11-21）

- `:app:lintDebug` 原有 **1 个 MissingPermission、1 个 NewApi** 错误：
  - `HorizonDiagActivity.start()` 增加显式 `ACCESS_FINE_LOCATION` 检查，再请求定位更新；
  - 移除 `values/themes.xml` 的 `android:windowLightNavigationBar`（API 27，minSdk 26；该属性默认 false，删除不改变深色主题表现）。
- 复跑结果：**0 errors**；剩余 54 条均为 warning/hint，其中 3 条是已知的 `Aligned16KB`（百度 `carnavi:9.0.2`），保留可见作为 SDK 更新监控。
- JVM `151/0/2`；`assembleDebug` 成功。


## 15. 日志采集边界（2026-11-21 澄清）

- **不需要打开“导航诊断/导出日志”界面才会记录。** 正常主页启动后日志已经在写。
- `diag/nav-trace.log`：`MainActivity.onCreate → NavTrace.init()` 时创建并持续追加；当前实现未按 `BuildConfig.DEBUG` 门控，debug/release 都会写。导航生命周期、心跳、地图 create/destroy、`DETACH` 等都在这里。
- `diag/camera-trace.jsonl`：仅 debug 构建；`AppGraph.initialize()` 初始化，巡航开始后按 HTTP 响应和每秒 GPS 写入，8 MB 轮转。release 不生成。
- `diag/horizon-diag.log`：只有打开“超视距路测诊断”Activity 时才由该页面自己的 Horizon/Lamp 探测写入；退出页面即停止，和主巡航日志无关。
- `NavDiagActivity`（导航诊断/导出日志）只**读取/打包**已有文件，不启动记录；`HorizonDiagActivity` 才会启动自己的探测。
- 路测建议：用 debug 包正常导航即可；回来后在诊断页分享 `nav-trace.log` / `camera-trace.jsonl`。如需干净会话，先在文件管理器/ADB 删除 `diag` 下旧文件，再按时间过滤。


## 16. 地图叠加层与导航状态恢复（MAP-01–06，2026-11-21）

> 独立验收清单：`MAP_RESTORE_ACCEPTANCE.md`。不是新 VA，不改 59 条计数；用于补上 2.9.3 道路验收中缺失的一组真实导航退出/重进场景。

### 16.1 代码检查与加固（`93ce6f2`、`32ac15f`、`6146e14`）

- **已有机制**：`stop()` 重置 `_state=NavUiState()`；`restoreCruiseScene()` 在 pre/post/verify 三次关闭车标、route layer、终点节点，恢复 `setMap2DLook(true)`、`STYLE_MAP_DAY`。
- **AAR 证据（`javap carnavi-9.0.2`）**：
  - `IBNMapManager.clearRouteLayer()` 是公开路线清理入口，实现调用 `BNRouteGuider.removeRoute(0)` + `showCarResultLayer(false)`；
  - `BNMapController.clearLayer(int)` / `showTrafficMap(boolean)` / `setMapPoiScene(boolean)` / `showLayer(int,boolean)` 可清理 POPUP/ROUTE_SPEC/UGC 层并恢复 POI/交通；
  - `BNRouteGuider.setIsOnlyDisplayMainRoute(boolean)` 在 Java 层存在，但 `carnavi:9.0.2` 的 .so 未实现对应 JNI；真机抛 `UnsatisfiedLinkError`，因此 MAP-04 关闭。
- **本轮补的缺口**：
  1. `restoreCruiseScene` 增加 `clearRouteLayer()`、逐层 `clearLayer(11/13/17/31/32/6016)`、`showTrafficMap(false)`、`setMapPoiScene(true)`、`showLayer(POI/POI_BKG/BASE_POI,true)`；`MapScreen` reset 再 `showMapPoi(true)`/`traffic=false`。
  2. `stop()` 清空 `routePaths/_routeTabs/_selectedRouteIndex`。
  3. `MapScreen` reset effect 增加 `navActive` 守卫，避免旧 reset 覆盖新导航。
  4. **MAP-04 关闭**：真机捕获 `UnsatisfiedLinkError`，确认 `carnavi:9.0.2` 未实现 `JNIGuidanceInterface.setIsOnlyDisplayMainRoute(long, boolean)`；已移除无效调用，不再每次启停抛异常。
  5. **底图/手势**：新增 `IBNMapManager.setNaviMapMode(NORMAL)`、`NavMapManager.handleMapThemeAndScene(1)`、`resetMapOverlays()`；`MapScreen` 重置 `showMapPoi(true)`/traffic false。待真机确认 POI 和单指拖动恢复。
- **明确不混用**：M03 只覆盖搜索预览返回；N06/N07 是回调线程/宿主 detach；都不能替代本组视觉验收。

### 16.2 当前状态

| 项 | 状态 | 证据/缺口 |
|---|---|---|
| MAP-01 底图/POI/手势 | **已关闭：SDK 边界** | 2026-11-22 14:51 复测三次 `restore` 均 `mapModeNormal=true themeScene=true overlays=true`；退出后 4 次触摸仅 `scrollWas=true`，POI/单指拖动仍不恢复。`ADD_MAP=false` 公开复位 API 已用尽，按总报告 §12.2 不重建 TextureMapView |
| MAP-02 叠加清理 | **已验证** | 2026-11-22 真机：`routeClear=true popup=[true×6] trafficOff=true`，绿边/路线/“大路多/走文宗路”气泡消失 |
| MAP-03 主页/小地图同步 | 未单独结论 | 共用同一个 TextureMapView；与 MAP-01 同源，封版不再单独验收 |
| MAP-04 候选路线 | **已关闭：SDK 二进制不支持** | `UnsatisfiedLinkError: JNIGuidanceInterface.setIsOnlyDisplayMainRoute(long, boolean)`；`carnavi:9.0.2` 的 .so 未实现该 JNI。已移除调用，接受现状 |
| MAP-05 立即重进 | **已验证** | 2026-11-22 真机确认退出后立刻二次导航正常 |
| MAP-06 连续 3 次 | 部分证据（封版保留） | 2 次会话 map create/destroy 1:1；未做 3 次循环，作为已知残余风险 |

### 16.3 底图/手势剩余问题（2026-11-22）

- 现象：退出后绿边/气泡已消失，但仍无 POI，且单指拖动被底层引擎忽略；`scrollWas=true` 但无相机移动。
- AAR 证据：`IBNMapManager.setNaviMapMode(MapTypeEnum)` 的 `NORMAL` 值为 1，内部转 `NavMapManager.setNaviMapMode(1)`；`NavMapManager.getNaviMapMode(1)==1`（normal），并公开 `handleMapThemeAndScene(int)`、`resetMapOverlays()`。`BNMapController.setNaviMapMode(int)` 是底层 native `setNaviMapMode`。
- 已按此复位 `NORMAL` 模式、页面场景/黑层和导航中隐藏的 overlays；不是延迟重试，也不是重建 TextureMapView。
- **结论（2026-11-22 14:51）**：三次 `restore` 均输出 `mapModeNormal=true themeScene=true overlays=true`；退出后 4 次触摸均为 `scrollWas=true`，但 POI 和单指拖动仍未恢复。说明 9.0.2 的 `ADD_MAP=false` 共享引擎在公开 API 层不可复位；按总报告 §12.2 不再重建 TextureMapView，MAP-01 结项为 SDK 边界。

### 16.4 验收要求

- MAP-02/MAP-05 已验证；MAP-01/MAP-04 已按 SDK 边界关闭；MAP-03/MAP-06 保留为历史残余记录。
- 2.9.3 已封版，不再为 MAP-01 改代码、重建 TextureMapView 或加延迟补丁。
- 59 条 VA 计数不变；MAP 组是独立验收项，不并入 59 条。


## 17. 配额、日志安全与 TTS 锁（2026-11-22）

### 17.1 HTTP cruise 配额节流（`32ac15f`）

- 证据：`camera-trace.jsonl` 在 13:05–13:10 原地 `speed_mps=0.0` 时仍每 10 s 发一次 `detection`；11-21 大量 `status=302 天配额超限`。
- 新增 `CruiseRequestPolicy`：
  - 首次请求立即发；
  - 行驶（>=5 km/h）最多 30 s 一次；
  - 静止且已有有效道路结果：位移 <25 m 不发；
  - 静止且无有效结果：最多 30 s 重试；
  - `status=302`：当前进程暂停请求 15 分钟并写 `[HTTP] quota 302` 日志。
- `BaiduCruiseProvider` 不再用会被数据代际重置的 `first` 直接发请求；网络循环仍 5 s tick，但由 policy 门控。
- 测试：`CruiseRequestPolicyTest` 6 条；`testDebugUnitTest` 累计 **151/0/2**。
- 未证明：真实行驶中的 30 s/25 m 阈值是否足够；302 后 15 分钟是否与百度日配额恢复一致。

### 17.2 红绿灯轮询

- `BaiduHorizonProvider` 原 `pollLamp` 每 1 s 调一次 `LampDynamicClient`（static 60 s 缓存，但 dynamic 仍每秒请求）。
- 现改为：200 m 内有已知灯/缓存灯 → 1 s；没有 → 10 s 发现轮询，并记录 `lamp poll interval`。
- 未证明：200 m 阈值与路口实际触发距离；仍需真实路口观察倒计时连续性。

### 17.3 AUTH 日志脱敏（`32ac15f`）

- `BaiduNavSource.onAuthResult` 原样打印 SDK 返回 JSON，包含明文 `ak/sk/token/uid`；已改为 `redactAuthMessage()`，四类字段统一 `***`，logcat 与 `nav-trace.log` 都走脱敏。
- 测试：`AuthRedactionTest` 2 条。
- **安全动作**：本次诊断日志已包含历史明文凭据；请删除旧 `nav-trace.log`/分享出去的诊断文件，并在百度控制台轮换 HORIZON AK/SK。代码修复不能追溯清除已泄露文件。

### 17.4 TTS wake lock 核对

- `TtsPlayer.speak()` 在 `try/finally` 中 `acquire(30_000)`/`isHeld` 释放；`stop()` 递增 generation、取消 Call、stop/release MediaPlayer，播放完成/异常/取消都会走 finally。未发现必须修改的泄漏路径；锁的 30 s 超时也由 MediaPlayer `setWakeMode` 覆盖播放尾。
- 未证明：真机长语音/锁屏下的音频焦点与锁时长；仍列道路验收。


## 18. 2.9.4(36) 纯 App 侧加固（2026-11-22）

> 起点：`v2.9.3` tag（`8454f4c`）。只动 4 项；未触碰 C01/L01/L02/G01/D02/F04、MAP-01/04、TextureMapView/场景恢复。未运行任何百度在线 API 测试。

### 18.1 VA-F10：guide 启动 RESUMED 门控（`16797e8`）

- 新增纯 `GuideStartGate`：`active/viewMatches/host/attached/size` → `START/WAIT_FOR_LAYOUT/ABORT`。
- `startWhenLaidOut` 读取 `lifecycleOwner` 当前状态；不是 `RESUMED` 时移除 App-owned guide view 并走 `failGuideStart`，不调用 `onStart/onResume`；布局超时也走同一 abort 路径。
- 新增 `GuideStartGateTest` 4 条（RESUMED 启动、STARTED/PAUSED/STOPPED/DESTROYED 中止、未布局等待、inactive/stale 中止）。
- 残余：真机在 320ms 窗口内切后台/锁屏的快检；无联网。

### 18.2 VA-F01：320ms 启动 token 边界（`16797e8`）

- `NavStartGate.consume(token, canStart)`：到点时若搜索已重开/页面不再 live，直接使 token 失效，后续 back/return 不能复活旧 `pendingStart`。
- `NavStartWindowEffect` 在 delay 结束后再次检查 `showSearch/live`，通过后才 consume。
- 新增/扩展现有 `NavStartGateTest`，覆盖“边界拒绝后旧 token 永不再启动”。
- 残余：手动 320ms 内重新搜索/返回快检；不依赖在线 API。

### 18.3 VA-F02：真实导航与演示互斥（`16797e8`）

- 新增 `NavModePolicy`（CRUISE/DEMO/REAL）：真实导航 active 时拒绝开启 demo；真实导航激活时自动清 demo；退出恢复 CRUISE。
- `CruiseScreen` 接入：`setDemo` 先过 policy；`LaunchedEffect(navActive)` 清被真实导航挤掉的 demo；模拟 job 只在 `demo && !navActive` 运行；启动导航前显式关 demo。
- 新增 `NavModePolicyTest` 4 条。
- 残余：手动 1.2s 内点“演示/总览”快检；不依赖在线 API。

### 18.4 VA-G03：Horizon loc.ts 保留真实定位时间（`16797e8`）

- `BaiduHorizonClient.sendLoc` 不再用 `now` 覆盖 `loc.ts`；新增 `HorizonLocStamp.resolve`：缺失/超过 60s/未来超过 5s 的 fix 直接拒绝；envelope `ts` 仍为发送时间。
- `buildHorizonLocMessage` 抽为可测函数；`HorizonLocStampTest` 6 条覆盖保留/过期/未来/边界及 JSON 字段。
- 残余：百度服务端是否假设 `loc.ts` 与 envelope 接近，仍需真实道路日志；App 侧已把发送窗口限制在 60s 内，不盲猜服务端时钟。未开网络对时设备的 wall-clock 漂移为可选观察项（`elapsedRealtimeNanos` 双时钟），不阻塞。

### 18.5 本轮计数与验证

- VA 计数：**35 代码已修改待验证 / 3 已验证 / 6 部分解决 / 5 暂缓 / 3 尚未开始 / 7 撤回 = 59**。
- F10、G03 从“尚未开始”进入“代码已修改，等待验证”；F01/F02 仍为“部分解决”。
- 自动化：`testDebugUnitTest` **166 / 0 / 2**；`:app:lintDebug` **0 errors**；`assembleDebug` 成功。
- 版本：`2.9.4 / versionCode 36`；**封版包** `dist/Velora-preview-debug.apk`，SHA-256 `e0b34d1e72998a4dbeb6b201199bd514026d5e3c942d423935991de55d165ee6`。
- **2026-11-22 装机冒烟**：主页巡航定位/限速正常；演示模式与真实导航启停正常，无误拦截/无 FATAL；F10/F01/F02/G03 正常路径无回归。
- 仍留日常顺路观察：F10 320ms 内后台/锁屏、F01 320ms 内重搜返回、F02 1.2s 内点演示、G03 真实道路 `loc.ts` 与服务端匹配；不需要联网测试新逻辑。

### 18.6 2.9.4 封版回执（2026-11-22）

- 版本：`2.9.4 / versionCode 36`；tag `v2.9.4`。
- 封版 APK：`dist/Velora-preview-debug.apk`；SHA-256 `e0b34d1e72998a4dbeb6b201199bd514026d5e3c942d423935991de55d165ee6`。
- 装机冒烟通过：主页定位/限速、演示、真实导航启停正常；F10/F01/F02/G03 正常路径无回归。
- 极窄窗口与 G03 道路样本不阻塞封版，按日常使用顺路观察；不跑在线 API。


### 18.7 独立只读代码审查记录（2026-11-22）

- 对 `v2.9.2 → v2.9.4` 完成独立只读代码审查（不修改 `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`）：**0 阻断 Bug / 0 回归**。
- 可选观察项：`HorizonLocStamp` 依赖 `GpsSample.timestampMs`（wall clock）；未开网络对时的设备可能存在时钟漂移，后续可选评估 `elapsedRealtimeNanos` 双时钟校验。当前不阻塞 v2.9.4，也不为此开联网测试。

## 19. 开源脱敏、双 AK 配置与高级服务降级（2026-11-26，工作区）

> 起点：`v2.9.4` / 36（HEAD `614d24c`）。本轮只改开源配置与降级保护，不改 `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`（保持只读），不改包名/签名，不跑百度在线 API 测试。

### 19.1 扫描结果与历史清理（2026-12-01 已重写）

- 工作区真实密钥曾出现在：
  - `docs/BAIDU_LANE_TICKET.md`（服务端 AK、Android 应用端 AK）；
  - `docs/legacy/2026-11-19/_audit_user_messages.txt`（两套 AK、MiMo Key、历史百度 auth 的 token/sk/uid、历史微信缓存路径、学校名称等身份信息）；
  - `docs/legacy/2026-11-19/handoff-original-2026-11-14/HANDOFF.md`（两套 AK、MiMo Key）；
  - 以及被上述文档派生的旧根目录文档（如 `DEVELOPMENT_HISTORY`、`NEW_AGENT_AUDIT`）。
- 已脱敏：当前工作区上述真实 AK/SK/MiMo Key 与 `wxid_*` 已替换为占位符；本地绝对路径（工作区/用户目录/旧微信缓存）已在非只读文档中替换为 `<workspace>` / `<home>` / `<local-path>`；个人身份信息（学校、姓名、QQ 邮箱/号码、Windows 用户名路径）已清除。
- `local.properties`、`backend/.env` 仍在本机保留真实值，但已被 `.gitignore` 排除，当前未被 Git 跟踪；不得上传。`dist/*.apk`、`*.jks`、`*.keystore`、日志/JSONL 也已排除。
- **隐私材料处理（2026-12-01）**：`docs/legacy/2026-11-19/_audit_user_messages.txt`（历史用户消息、GPS 轨迹/坐标、速度日志）已从公开树与 Git 历史中整体移除；本地保留重写前备份 bundle，不随仓库分发。`docs/evidence/` 保留（不含密钥/身份信息）。
- **Git 历史已重写（2026-12-01）**：用 `git filter-repo --replace-text` + mailmap 对全部 refs（含 tags）重写；旧 commit 的 AK/SK/MiMo Key、学校/姓名/QQ 邮箱、`wxid_*`、`C:\Users\<user>` 路径均已替换；commit author/committer 统一为 GitHub noreply 身份。重写后所有 commit SHA 与文档中记录的旧 SHA 不再对应，旧 SHA 仅作历史标注。
- `local.properties` / `backend/.env` 从未被 Git 跟踪；历史中没有 `*.apk`。
- **密钥轮换（用户决定，2026-12-01）**：项目尚未公开推广，暂不轮换百度 AK/SK 与 MiMo Key；后续对外分发前应重新评估。

### 19.2 双 AK 与安全存储

- 新增 `data/settings/SecretStore.kt`：`EncryptedSharedPreferences`（Android Keystore）保存服务端 AK/SK、MiMo Key、Android 应用端 AK；旧的 no-backup DataStore `direct_ak` 只在启动时一次性迁移后删除。
- 设置页“数据服务（可选）”提供四项输入/修改/恢复内置，列表只显示 `前4+••••+后2`；输入框使用密码视觉变换。服务端 AK 保存后由 `AppGraph` 重建 Provider 并重连；MiMo Key 下一次播报生效；地图 AK 需重启 App。
- 服务端 AK/SK 与地图 AK 分离：服务端 AK 仍走 `HORIZON_AK` 逻辑及 `api_cruise`/lamp；地图 AK 走 `BuildConfig.BAIDU_MAP_AK` / Manifest，并在 `BaiduMapSdk.initialize` 前调用 `SDKInitializer.setApiKey`（已用 `base-9.0.0.aar` 的 `javap` 核实方法存在；真机动态生效仍待验证）。
- `local.properties.example` 已加入；`README.md` §4.1 补充两套 AK 申请、包名+SHA-1、工单开通超视距/红绿灯、MiMo Key 与编译期回退说明。
- SK 说明：当前百度接口仅以 AK 鉴权，SK 加密保存为可选的未来签名备用，不参与当前请求；空 AK 才视为服务端未配置。

### 19.3 未配置/过期优雅降级

- 服务端 AK 为空：`AppGraph` 使用 `NoOpProvider`，不创建 Horizon WebSocket/HTTP/lamp；设置页显示“未配置服务端 AK”，三项状态为“未配置（不请求）”。
- 新增 `data/service/ServiceFailurePolicy.kt` 与 `ServiceStatusStore`：
  - 302/配额：暂停 15 分钟；401/403 或“权限/未开通/过期/失效”等消息：暂停 30 分钟；普通网络/未知非 0 状态按 2s→30s 退避。
  - Horizon 鉴权失败不再每 30s 重连刷日志：一次告警、长退避；lamp 失败时暂停轮询并按状态展示；HTTP 鉴权/配额失败清空旧 `RoadData`，避免旧电子眼/区间继续显示。
  - 所有失败日志通过 `SecretRedaction` 脱敏；`NavTrace`、`CameraTraceJson`、`LampDynamicClient`、Horizon 诊断页均接入脱敏。
- 设置页状态展示：超视距/红绿灯/HTTP 巡航分别为“未配置/连接中/正常/暂不可用/未开通或已过期/配额已用尽”；不影响基础 GPS 车速表、地图浏览与导航。

### 19.4 本轮验证

- JVM：**175 / 0 failures / 2 live skipped**（新增 `ServiceFailurePolicyTest` 4、`SecretRedactionTest` 3、`BaiduCruiseProviderLifecycleTest` 2：空配置不请求、鉴权失败清空并按 30 分钟暂停）。
- `:app:lintDebug`：**0 errors**（49 warnings、6 hints，均为既有 debug 文本类提示）。
- `assembleDebug`：**BUILD SUCCESSFUL**；未运行 `build.ps1`，未覆盖 `dist/Velora-preview-debug.apk`。
- 未执行真机/道路/在线 API 测试；动态地图 AK 注入、设置页保存后重连、锁屏 TTS 仍需真机顺路验证。

### 19.5 剩余风险 / 待确认

- **Git 历史已在 2026-12-01 重写并强推**（`git filter-repo`，全部 refs/tags）；旧 commit 不再沿历史可达，GitHub 侧残留的旧对象会由平台回收。密钥轮换按用户决定暂缓。
- `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 内的 Windows 用户名路径已替换为 `C:/Users/<user>/...`（仅此一处隐私性替换，结论未改）。
- 服务端 SK 当前不参与签名；若后续百度要求 `sn`，需要新增签名实现与测试，不能假设 SK 已生效。
- 高级服务权限/配额的真实返回码仍需用现有日志或控制台确认；本轮只按分类策略处理，不做在线探测。

## 20. 交互式 UI 演示页（2026-11-26）

- 新增根目录 `README.md`（公开落地页）与 `docs/index.html`（单文件、零外部依赖的交互式演示）。
- 演示页严格参考 Compose 实现：
  - `CruiseScreen`：地图背景、296dp 速度环、限速圆牌、电子眼胶囊、区间平均圆盘、多方向红绿灯胶囊；
  - `SpeedGauge`：45° 起、270° 扫角、200 km/h 满量程、超速红色/闪烁；
  - `StatusBadge`：`OVER` 红色半透明“超速”，`SEVERE` 实心红底“超速 · 前方测速”；
  - `CameraCapsule`：限速小圆牌、摄像头图标、距离 + 类型；
  - `TrafficLightCapsule`：直行/左转/右转三行、红黄绿圆点与读秒；
  - `IntervalAvgCircle`：环形进度、区间平均数字；场景 4 显示。
- 左侧 Canvas 动态道路：车道线随车速流动，电子眼门架/区间门架/路口灯随距离逼近；顶部提供开始/暂停、自动连播、手动车速，5 个一键场景（正常/800m 电子眼/超速/区间/红绿灯）。
- 右侧手机画面与左侧同状态联动，底部语音字幕随场景/车速/灯色更新；桌面左右分栏，≤900px 上下自适应。
- `README.md` 增加“UI 演示与截图”板块、GitHub Pages 入口说明，以及 `docs/images/` 真机截图占位（`cruise.png`、`camera.png`、`traffic-light.png`、`interval.png`）。
- 本地验证（2026-11-26）：
  - 浏览器直接打开 `docs/index.html`，Console **0 errors**；
  - 5 个场景切换、开始/暂停、手动车速滑块均正常；
  - 电子眼胶囊已修正到语音条上方，区间平均圆盘与红绿灯三行读秒可见；
  - 无网络请求、无外部字体/图片/脚本依赖。
- 未真机截图；`docs/images/` 仅占位，待后续补图。

## 21. 零百加速整合（2026-11-27，main 工作区）

- 旧项目路径：`<workspace>/archive/SpeedMeter-accel-zero100`（历史独立项目，未修改其源仓库）。
- 范围边界：未改 `CruiseScreen`、百度地图/导航 SDK、`CruiseRequestPolicy`、`HorizonLocStamp`；主页无任何零百按钮/浮层。
- 唯一入口：设置 → 性能测试 → 零百加速，启动独立 `feature.accel.ui.AccelActivity`（Manifest 已声明，exported=false）。
- 直接复用（Java 核心原样迁入 `feature/accel/core`，仅改包名）：
  - `TestMode`：0–100/0–200/60–160/100–200/0–400m 定义、起止速度、超时与分段数；
  - `ZeroHundredSession`：静止 2s、0.5 km/h 插值起步、终点插值 + 下一样本确认、GPS 中断/减速/超时无效、辅助候选验证、质量分级；
  - `PerformanceCalculator`：线性插值、10 km/h 分段、总/分段 G、距离梯形积分、GPS 频率；
  - `TestSample` / `TestRecord` / `SegmentResult` / `GnssFix`：原始样本与结果模型；
  - `TestStore` → 本地 SQLite `velora_accel.db`：按旧 v3 schema 保存 tests/samples/segments，新增 `bestValid(mode)`；旧 App 的 `speed_tests.db` 因包名/沙箱不同不迁移，新记录从空开始；
  - `AccelSpeedFilter`：从旧 `SpeedEngine` 提取的两次定位间短时预测 + 0.12s 修正滤波，仅用于 UI 速度显示，计时仍用原始 GNSS 速度。
- 数据接入：`AccelViewModel` 只读订阅 `AppGraph.locationRepository.latest`；仅接收 GPS/FUSED、有速度、有效 monotonic 时间的样本；不创建 provider、不发起百度请求。
- UI：强制 `SpeedLimitMeterTheme(darkTheme=false)`，复用 `LightSlmColors`；296dp、45°/270° 开口大圆弧、灰轨道、品牌蓝进度、细体 tabular 计时；状态胶囊与成绩卡复用 Velora 白色圆角/细边框/轻阴影；底部“开始准备/取消准备/结束/再测一次 + 重置”；仅显示 0–60、0–100、历史最佳。
- 新增 JVM 单测 **20 条**（175 → 195）：
  - `PerformanceCalculatorTest` 8；
  - `ZeroHundredSessionTest` 9；
  - `AccelSpeedFilterTest` 3。
- 本地验证：`testDebugUnitTest` **195 / 0 failures / 2 live skipped**；`lintDebug` **0 errors**（49 warnings/6 hints，均为既有 debug 文案/旧 SDK 提示）；`assembleDebug` 成功。
- 未执行真机/真车 0–100；当前无 adb 设备；没有精度结论。首版加速度计辅助未接线（session 固定 `assistEnabled=false`），§22 已接回；不把传感器值当成绩。
- 未触碰 `public-main`，未 `git push`。

## 22. 设置收口 + 加速度计辅助 + 零百 UI 减法（2026-11-27）

### 22.1 设置页收口

- 设置首页的「数据服务」收敛为一张 `数据服务与密钥` 入口卡，副标题实时概括 `HTTP / 超视距 / 红绿灯`（例如“HTTP 正常 · 超视距/红绿灯不可用”）。
- 二级 `DataServicesPage`：只保留服务端 AK、Android 应用端 AK、MiMo Key 三项配置 + 超视距/红绿灯/HTTP 三个状态；服务端 SK 从 UI 隐藏，`AppSettings.serverSk` 与 `SettingsRepository` 兼容字段保留。
- 大段内联说明移除，填写说明只在“修改”弹窗中出现；保留恢复内置/确认流程。
- Android 应用端 AK 下方显示本包真实签名 `SHA-1` 与包名，并提供一键复制；读取失败显示 `—`，不伪造。
- 系统返回从数据服务页回到设置首页，不直接关闭设置。

### 22.2 加速度计辅助接回

- 从旧项目历史 `79cefff`/`ZeroHundredActivity` 读取原始传感器实现并接入 `feature/accel`：
  - `TYPE_LINEAR_ACCELERATION` 优先；无该传感器时回退 `TYPE_ACCELEROMETER` + `alpha=0.80` 重力高通；
  - `TYPE_GYROSCOPE` 计算角速度模长，>0.8 rad/s 排除转弯误触发；
  - `SENSOR_DELAY_GAME`，使用 `event.timestamp`（与 GNSS elapsedRealtime 同时基）；
  - 沿用 `ZeroHundredSession` 的 1.2 m/s²、持续 150ms、GNSS 2s 内确认、只对静止项目生效。
- 开关持久化在 `velora_accel_prefs/zero100_assist`，默认关闭；只注册于 `AccelActivity` 前台且存在未结束的准备/测试会话；退出、退后台、结束、重置立即 `unregisterListener`。
- 零百页右上角提供克制的 `辅助 开/关/不可用` 胶囊；运行/终点确认期间锁定，不能中途改辅助。
- 新增 JVM `AccelAssistPolicyTest` 3 条（注册条件、禁用/无传感器、运行中锁定）。

### 22.3 零百 UI 减法

- 顶部仅保留 `< 零百加速` + 右上辅助胶囊；删除“性能测试 / 0–100 km/h / 静止起步 · 分段计时”重复文字。
- 中央计时数字改为 `FontWeight.ExtraLight` + `tnum`；保留 296dp、45°/270° 开口弧、灰轨道、品牌蓝进度和主页同源留白。
- 删除“准备就绪”和“成绩”两张大白卡：
  - 状态压缩为圆环下方一行轻提示；
  - `0–60 / 0–100 / 历史最佳` 改为低高度、无边框/低对比的横排胶囊；
  - 底部主操作改为浅色描边胶囊（文字使用品牌蓝/浅红），不再使用粗大纯蓝实心按钮；“重置”保持纯文字轻操作。
- 数据服务/性能测试入口只在设置页，巡航主页未新增任何按钮或浮层。

### 22.4 本轮验证

- JVM：**198 / 0 failures / 2 live skipped**（195 + `AccelAssistPolicyTest` 3）。
- `lintDebug`：**0 errors**（35 warnings / 6 hints；均为既有 debug 文案/旧 SDK 提示）。
- `assembleDebug`：成功。
- 新测试 APK：`D:/1/Velora-zero100-test-debug.apk`；大小 **121.57 MiB**；SHA-256 `29c41a99a6830371bfa62b7933e3f6fe793ef72a8cc54a36cbe1b94d1af38e60`；`dist/Velora-preview-debug.apk` 未覆盖。
- 未真机/真车测试；传感器注册、SHA-1 复制、设置二级页与极简 UI 需实机确认。
- 未触碰 `public-main`，未 `git push`；审计总报告保持只读。

## 23. 开源发布前同步与公开包构建（2026-11-27）

### 23.1 最终演示页字与车模

- `docs/index.html` 保持既有布局、配色、4 段剧本和右侧手机 UI；本轮只收口两处：
  - 红绿灯倒计时改为独立真实时钟，阶段①按 `1.0x` 推进，读秒严格 1:1；其他阶段仍为 `2.5x`。实测 2.11s 挂钟时间读秒 `16 → 14`，车辆前进 30.6m，左右两侧同步。
  - 左侧车模重绘为更端正的高角度车尾：收窄下包围外扩、抬高车顶轮廓、规整梯形后窗、小后视镜、宽厚后轮、连续贯穿式 LED 尾灯与克制接地阴影。
- 浏览器验证：4 段切换、暂停/开始、重播和左右同步正常；Console 0 个页面错误。

### 23.2 main 文档与提交

- 根 `README.md` 补齐：
  - 设置 → 性能测试 → 零百加速，以及默认关闭、仅前台准备/测试注册的加速度计起步辅助；
  - 设置 → 数据服务与密钥，三项配置、服务端 SK 隐藏兼容、Android 应用端 AK 的 SHA-1/包名一键复制；
  - 公开发布包只内置 `baidu.map.ak`，不内置服务端 AK/SK 与 MiMo Key。
- 已提交到本地 `main`：`b0e8ab2`（`docs/index.html` + 根 `README.md`）。本轮未改 Kotlin/Gradle/Manifest，沿用 198/0/2 单测基线。

### 23.3 public-main 单 root 快照

- `public-main` 重建为无父提交的 root commit：`abc48284d5a53e4ea44c0b4228b4a71d20a65f0d`；tree `907d7c7cd33e92772e5a0430cdfe83eabbebac51`；188 个文件；`git rev-list --count public-main` = **1**。
- 与 `main` 的差异仅为有意排除的 94 个文件（`backend/`、`prototype/`、历史/证据/审计文档、dist/build 等）；所有公开源码、`docs/index.html`、`docs/images/` 与精选公开文档内容与 main 一致。
- 全树复扫结果：
  - `local.properties` 中真实 map AK / horizon AK / MiMo Key：**0 命中**；
  - `wxid`：**0**；
  - 本地路径 / 用户目录 / AppData：**0**；
  - token、私钥、GitHub/OpenAI/阿里云/Google/Slack 密钥模式：**0**；
  - `docs/images/*` EXIF 0 条、PNG text/info chunk 0 个；
  - 仅公开包按设计包含 `baidu.map.ak`，供地图/导航/基础车速与零百开箱使用。

### 23.4 公开 APK

- 构建前临时将 `local.properties` 的 `horizon.ak`、`horizon.sk`、`mimo.api.key` 置空，仅保留 `baidu.map.ak`；`assembleDebug --rerun-tasks` 成功。
- 生成 BuildConfig 核对：`BAIDU_MAP_AK` 存在；`HORIZON_AK`、`HORIZON_SK`、`MIMO_API_KEY` 为空。
- 产物：`D:/1/Velora-public-release.apk`；大小 **127,239,137 bytes（121.34 MiB）**；SHA-256 `57354fb3be0e7a2da0017a9fd93433a365924bbf9897b2e37d91c552893bafd5`。
- 版本：`2.9.4` / versionCode `36`；签名仍为 Android Debug 证书（SHA-256 `18fcfbb0c08687a5f5995d56c5a97dfa67d8e2d58005d1d142cb50c3029f31bd`）。
- APK 内嵌扫描：map AK 存在；horizon AK、MiMo Key **均不存在**。
- `local.properties` 已按原始字节恢复，SHA-256 与构建前一致；`dist/Velora-preview-debug.apk` 未覆盖。

### 23.5 边界

- 未执行 `git push`；未推 tags。
- `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 保持只读，未修改。

## 24. README 首页重写与再次公开同步（2026-11-27）

### 24.1 README

- 根 `README.md` 重写为面向访客/贡献者的 GitHub 首页：
  - 一句话定位 + 在线交互演示入口 + 6 图 3×2 网格；
  - 核心功能、下载 APK、源码构建、设置与密钥、已知限制、技术栈、参与贡献、安全；
  - 图片直接内嵌：`cruise.png`、`camera.png`、`overspeed.png`、`overspeed-severe.png`、`traffic-light.png`、`interval.png`；
  - 删除“复用旧零百状态机”“serverSk 兼容字段”“build.ps1 覆盖旧包”“MAP-01/MAP-04”等内部表述；
  - AK 说明仅保留一张表 + 一段配置指引。
- `docs/images/前方有电子眼，但未超速状态.png` 已重命名为 `docs/images/camera.png`；`docs/images/` 收敛为 6 张展示图。
- 提交：`ae88714`（`docs: rewrite README as public project homepage`）+ `719b619`（措辞收口）。本轮未改 Kotlin/Gradle。

### 24.2 public-main 再次同步

- 重建单 root commit：`581c80432d9dcf26cd4a0d6e619927ee87a35604`；tree `dfa9d10b37d31f60cf73822792d00738e33317b0`；**183 个文件**；无父提交，`git rev-list --count public-main` = **1**。
- `README.md`、`docs/index.html`、6 张公开截图与源码内容和 `main` 一致；与 `main` 的差异仍仅为 94 个有意排除文件。
- 再次全树复扫：
  - 真实 map AK / horizon AK / MiMo Key、`wxid`、本地路径、token/私钥模式：**0 命中**；
  - 6 张图片 EXIF 均为 **0**，无 GPS/XMP/文本元数据；`camera.png` 仅保留 sRGB/gamma/dpi 色彩辅助块。
- 公开 APK 未重建；`D:/1/Velora-public-release.apk` 保持 SHA-256 `57354fb3be0e7a2da0017a9fd93433a365924bbf9897b2e37d91c552893bafd5`。
- 未执行 `git push`；审计总报告保持只读。

## 25. 严重超速 GIF 与设置入口说明（2026-11-27）

### 25.1 GIF

- 基于 `docs/index.html` 的真实严重超速画面生成 `docs/images/overspeed-severe.gif`：
  - 70 km/h、限速 60、红色严重超速徽章、111m 测速胶囊；
  - 300×610，10 帧，160ms/帧，1.6s 无缝循环；
  - **302,557 bytes**，256 色无抖动调色板，体积小于 1 MB；
  - 速度数字、红色仪表弧与警示徽章按页面 `blink` 动画节奏闪烁。
- README 顶部 3×2 展示表已用 GIF 替换原 `overspeed-severe.png`；静态 PNG 已删除。
- GIF 仅含 GIF89a 循环/帧时长信息，无 EXIF、GPS、XMP 或文本元数据。

### 25.2 设置入口说明

- README「快速上手」新增：
  - 点击巡航主页右上角迷你地图区域 → 完整地图页；
  - 完整地图页右上角点击设置（⚙）→ 数据服务与密钥；
  - 源码构建用户即使因未配置 `baidu.map.ak` 看到空白地图，点击该空白区域仍可进入地图页并打开设置。
- 提交：`a35dd93`（`docs: add severe overspeed GIF and settings entry guidance`）。

### 25.3 public-main 再次同步

- 单 root commit：`e7a0a8c63d71ad2a578a28ab39c8e81af29a0fbe`；tree `1a131488bb314b547f4449b5d666a3fd0cb4aec2`；**183 个文件**；无父提交，`git rev-list --count public-main` = **1**。
- 再次全树复扫：真实 map AK / horizon AK / MiMo Key、`wxid`、本地路径、token/私钥模式均为 **0 命中**；6 张展示图无敏感元数据，GIF 无文本块。
- 未执行 `git push`；审计总报告保持只读。

## 26. 移除地图演示导航 + 零百辅助文案（2026-11-27）

### 26.1 清理清单

- 地图页顶栏删除遗留「演示」按钮及 `onToggleDemo`/`demo` 参数。
- 删除仅服务于模拟演示导航的：
  - `data/nav/SimNavSource.kt`
  - `data/nav/SimNavSourceTest.kt`
  - `ui/nav/NavModePolicy.kt`
  - `ui/nav/NavModePolicyTest.kt`
  - `ConnectionStatus.SIMULATION`
  - `BaiduNavSource.startGuide(simulate)` 的模拟参数；现在固定 `IS_REALNAVI=true`
- `CruiseScreen` 删除 demo 状态、模拟 Job、demo 返回分支与 demo/真实导航互斥包装；真实导航仍由 `navActive`、`NavStartGate`、`NavStartWindowEffect` 驱动。
- `NavSource` 接口从 `SimNavSource.kt` 拆到独立 `data/nav/NavSource.kt`，真实桥接继续实现。
- 保留并核对真实导航链路：`GuideStartGate`、`NavStartGate`、`NavStartWindow`、`restoreCruiseScene`、`BaiduNavSource.stop()`、`NaviGuideHost`。
- `NavStartWindowTest` 删除 demo 场景，改为“离开地图页取消 pending start”；`assembleDebugAndroidTest` 编译通过。
- `AccelScreen` 右上胶囊文案改为 `加速度计辅助计算 开/关/不可用`；字号 9.5sp、水平内边距 8dp、单行不换行。
- 同步更新 `ARCHITECTURE.md`、`project-docs/README.md`、`HANDOFF.md`、`BUG_TRACKER.md` 中已失效的 demo/NavModePolicy 描述。
- 提交：`5974273`（`refactor: remove map demo navigation and clarify accel assist`）。

### 26.2 验证

- `testDebugUnitTest`：**188 / 0 failures / 2 live skipped**（删除 4 条 NavModePolicy + 6 条 SimNavSource 测试）。
- `lintDebug`：**0 errors**（52 warnings / 6 hints；均为既有依赖/旧 SDK/调试文案提示）。
- `assembleDebug`：成功。
- `assembleDebugAndroidTest`：成功。

### 26.3 公开 APK

- 构建前临时清空 `horizon.ak`、`horizon.sk`、`mimo.api.key`，仅保留 `baidu.map.ak`；`assembleDebug --rerun-tasks` 成功。
- BuildConfig：`BAIDU_MAP_AK` 存在；`HORIZON_AK`/`HORIZON_SK`/`MIMO_API_KEY` 为空。
- 产物：`D:/1/Velora-public-release.apk`；**127,239,137 bytes（121.34 MiB）**；SHA-256 `50b89b6b1e056fe8f2b93cad670fc68a49cc0651e317467c2c99685323a65378`。
- 版本 `2.9.4` / 36；Android Debug 证书 SHA-256 `18fcfbb0c08687a5f5995d56c5a97dfa67d8e2d58005d1d142cb50c3029f31bd`。
- APK 内嵌扫描：map AK 存在；horizon AK / MiMo Key 不存在；`SimNavSource`/`NavModePolicy`/旧「演示」按钮字符串均不存在；`加速度计辅助计算` 存在。
- `local.properties` 按原始字节恢复，哈希一致；`dist/Velora-preview-debug.apk` 未覆盖。

### 26.4 public-main

- 单 root commit：`4ef32cd34a7404d72d02030e16dac1b069dfa798`；tree `de3208e139160b25e02aebf3cd7e1a22c52d852f`；**180 个文件**；无父提交，`git rev-list --count public-main` = **1**。
- 全树复扫：真实 map/horizon AK、MiMo Key、`wxid`、本地路径、token/私钥模式均 **0 命中**；6 张展示图无敏感 EXIF/文本元数据；GIF 仅含循环/帧时长信息。
- 未执行 `git push`；审计总报告保持只读。

## 27. 实机截图整理、README 图解与公开同步（2026-11-27）

### 27.1 11 张新增图片

| 原文件 | 新文件名 | 内容 |
|---|---|---|
| `d62ac5120d9f8771132a1a79b3e0ac53.jpg` | `nav-search.jpg` | 百度地点搜索结果 |
| `dc7e05dd034a35364ee62af3cda12347.jpg` | `nav-route.jpg` | 多方案路线预览 |
| `c1b3a916ba627f8a062f6a9ce50e057f.jpg` | `nav-3d.jpg` | 3D 导航 |
| `8bcfd6b33d1954073591662b0daf79dc.jpg` | `settings-home.jpg` | 设置首页 |
| `934df641ea2cbdb9de2f6c267bfe5b3d.jpg` | `map-browse.jpg` | 完整地图页 |
| `ecb5c19e59dbaf07efc32747cf9851d8.jpg` | `zero100.jpg` | 零百加速与辅助开关 |
| `屏幕截图 2026-11-27 171116.png` | `baidu-console-advanced-websocket.png` | 高级服务 / 超视距巡航 |
| `屏幕截图 2026-11-27 171202.png` | `baidu-console-server-app.png` | 创建服务端应用 |
| `屏幕截图 2026-11-27 171231.png` | `baidu-console-traffic-light.png` | 红绿灯服务工单提示 |
| `屏幕截图 2026-11-27 171402.png` | `baidu-console-android-app.png` | 创建 Android 应用 |
| `屏幕截图 2026-11-27 171449.png` | `baidu-console-android-sha1.png` | 包名 / SHA-1 表单 |

- 逐张人工检查：**没有完整 AK/SK、真实姓名、手机号、微信号**；控制台截图均为空表单或服务列表，未包含账号/密钥。无图片需要剔除。
- 地图截图仅包含南京市/仙林一带的粗略位置与公共 POI，无精确住址。
- 所有图片重新编码去除 EXIF/文本元数据：PNG info 为空；JPEG 仅保留 JFIF 格式标记；GIF 仅保留循环/帧时长。
- `README.md` 顶部保留 3×2 巡航图画廊和 `overspeed-severe.gif`；新增 6 张导航/设置/零百实机图与 5 张百度控制台图，全部放进 `<details>` 折叠块，避免主页变长。

### 27.2 README 与提交

- 保留用户原有口吻，补齐：
  - 真实数据边界、粗略定位/高精 GPS 的界面表现；
  - 设置入口与空白地图仍可点击；
  - 零百入口与「加速度计辅助计算」；
  - 导航真实吐槽；
  - 百度高级服务 15 天试用与两套 AK 手把手教程；
  - 在线演示 `https://zouhhx.github.io/Velora/`、仓库 `https://github.com/zouhhx/Velora`。
- 提交：`8e34962`（`docs: organize screenshots and rewrite README`）。

### 27.3 public-main

- 单 root commit：`c517e12196bbafe09d0a38fbd32ecce181f4f87c`；tree `e5c6ca139bce5102e0eb1e078c971cf58049bb33`；**191 个文件**；无父提交，`git rev-list --count public-main` = **1**。
- 全树复扫：真实 AK/SK、MiMo Key、`wxid`、本地路径、token/私钥模式 **0 命中**；17 张图片 EXIF/文本元数据均为 0。
- 手机号正则唯一命中为 `BaiduHorizonProtocolTest.kt` 中百度路网 `link_id=16289313980`（4 次），人工确认不是手机号；未改 Kotlin。
- 公开 APK 未重建；仍为 SHA-256 `50b89b6b1e056fe8f2b93cad670fc68a49cc0651e317467c2c99685323a65378`。
- 未执行 `git push`；审计总报告保持只读。

## 28. B 方案独立 NavActivity 空壳实验（2026-11-29，exp/nav-activity）

> 分支：`exp/nav-activity`，基于 `main` / v2.9.4（HEAD `5017528`）。本轮只做空壳验证，不进入 `main`，不触碰 `public-main`；`VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 未修改。
> 详细验收步骤见 `EXP_NAV_ACTIVITY.md`。

### 28.1 范围

- 新增 `ui/nav/NavActivity.kt`：独立 Activity 托管百度 guide view，`ADD_MAP=true`，SDK 自带地图/HUD/手势/生命周期；`onStart/onResume` 前要求宿主 RESUMED 且视图已布局；退出执行 `onPause → onStop → onDestroy(false)` 并移除 guide view。
- `CruiseScreen.MapChromeHost`：路线就绪后启动 `NavActivity`；返回时清掉主屏预览路线。原 `BaiduNavSource.startGuide()`（`ADD_MAP=false`）保留，但本实验不调用。
- `AndroidManifest.xml`：注册 `.ui.nav.NavActivity`，`exported=false`。
- 刻意未迁：自定义 `NavHud`、MiMo TTS、路线对比、电子眼/红绿灯自定义胶囊；未写主屏 `TextureMapView`，未重建/销毁主屏地图；未设置 guide view `isClickable/isFocusable=false`（避免重踩 2.10.0 可能的手势坑）。
- 首轮退出清理刻意不调用 `MapSceneController`；2026-11-29 真机发现共享引擎污染后，§29 已在退出路径补回 `restoreCruiseScene`/`detach`/`NavSceneRevision`，仍不重建主屏地图。
- 未做自动化在线 API 探测；真人点导航会产生正常百度算路请求。

### 28.2 三个真机验收指标

1. `NavActivity` 内单指拖动是否可用（`NAV-01`）。
2. 退出回 `MainActivity` 后，底图 POI 与单指拖动是否 100% 完好（`MAP-01`）。
3. 连续进出 3 次是否卡顿、白屏、无图或闪退（`O02` / 2.10.0 旧风险）。

### 28.3 首轮空壳构建（2026-11-29 上午，历史）

- JVM：**188 / 0 failures / 2 skipped**（当前 `main` 在 §26 移除演示测试后的基线；首轮未新增测试；不是旧文档的 198）。
- `lintDebug`：**0 errors**。
- `assembleDebug`：**BUILD SUCCESSFUL**。
- 实验包：`D:/1/Velora-exp-nav.apk`；127,378,675 bytes（121.48 MiB）；SHA-256 `255f00f0b0be85b8e4a8e9cd2600049731ff86fdb4953bf5f7645902530e806d`。
- 签名：Android Debug 证书 SHA-256 `18fcfbb0c08687a5f5995d56c5a97dfa67d8e2d58005d1d142cb50c3029f31bd`；`dist/Velora-preview-debug.apk` 未覆盖，仍为 `e0b34d1e72998a4dbeb6b201199bd514026d5e3c942d423935991de55d165ee6`。
- 未执行 `git push`；未真机/真车测试；没有精度/隔离结论。

### 28.4 未验证/风险

- 独立 Activity 是否真正隔离共享 native 引擎，仍需真机看主屏 POI/手势；失败时不要进入第二阶段。
- 首帧黑屏、原生面板上滑、第二次/第三次导航无图或 native 崩溃仍是 2.10.0 旧风险，需按 `EXP_NAV_ACTIVITY.md` 逐项记录。
- 空壳没有自定义 HUD/TTS/路线选择；通过后才讨论迁移，不能把空壳通过写成正式导航已验收。

## 29. exp/nav-activity 首轮真机回归与修复（2026-11-29）

> 仍在 `exp/nav-activity`；`main`/`public-main` 未动，未 push。`VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 未修改。

### 29.1 真机现象

1. `NavActivity` 的 HUD/路牌/车道/距离正常，但导航地图停在北京市；手动拖到当前位置也没有路线绘制。
2. 退出 `NavActivity` 后主屏没有回到样式 A（浅色 2D、POI、可单指拖动），而是样式 B（无 POI、导航配色、不可拖），并叠加刚导航的路线。
3. 室内无 GPS 静置：速度计提前出现，显示 2/3/5 km/h 漂移；用户同时感觉“0”字重变粗、仪表出现动画生硬。

### 29.2 根因

- **导航地图卡北京**：`ADD_MAP=true` 时 guide 使用百度 outer navi `MapView`。首轮只把 guide view 加入 `FrameLayout`，没有检查 `getMapManager().getMapView()` 是否挂载；更关键的是没有先调用 `BaiduNaviManagerFactory.getBaiduNaviManager().externalLocation(true)`，SDK 内部 `l.j()` 为 false，`setMyLocationData` 全部走 `not use extra loc` 丢弃。HUD 回调正常，但地图相机/车标停在 SDK 默认北京，路线在视野外。
- **退出污染**：native 地图引擎进程级共享。`MapSceneController` 调的是导航引擎 `BNMapController`/`NavMapManager`，能清全局路线层，但控制不了主屏 `TextureMapView`（map SDK view）的 POI/2D/手势 scene。独立 Activity 只隔离 view/window，没有隔离 native engine；所以路线能抹掉，样式 B 仍在。`MAP-01` 未解决。
- **室内假速度**：`LocationQuality.canShowSpeed` 只按 `GPS/FUSED + accuracy + speedAccuracy` 放行；FUSED 在室内可给出 2–5 km/h 融合速度。另 `getLastKnownLocation` 的缓存 seed 携带原始 speed，App 刚启动时可能仍在 3 s 速度窗口内。
- **字体/动画**：`SpeedGauge` 代码未改，仍是 `FontWeight.Light`；首轮调用点仍是 `if (state.showSpeed)`，本身没有入场动画。首轮问题是 `showSpeed` 在室内被错误置 true，仪表以 0 km/h 从启动就存在，视觉上像“字重变粗、动画消失”。二轮获用户特批，仅在调用点外包 `AnimatedVisibility` 加淡入/缩放/淡出，未改布局、字号、字重、颜色。

### 29.3 修复

- `GpsSample` 增加 `satelliteCount/hasSatelliteCount`；`MultiSourceLocationSource` 从 `Location.extras["satellites"]` 读取，并给缓存 seed 去掉 speed。
- `LocationQuality.canShowSpeed`：FUSED 无卫星信息一律不显示速度；有卫星信息时少于 4 颗不显示；GPS 无 extras 保留旧兼容。
- `MultiSourceLocationSource.emitBest`：不再在 FUSED/GPS 之间来回切换整个样本（这是 UI 频繁重组/卡顿的来源）；保持稳定位置样本，只把 GPS 的 speed 字段合成进 FUSED 样本并标记 `speedFromGnss`。
- `LocationRepository`：`accuracyM` 按 5m 量化；`ageMs` 单独变化不再发布新 status，避免 1–2 Hz 的无效下游 combine。
- `NavActivity`：`attachNaviMapIfNeeded()` 把不在宿主内的 navi `MapView` 放到 host 索引 0（guide HUD 下方）；**先调用 `BaiduNaviManagerFactory.getBaiduNaviManager().externalLocation(true)`**，否则 `setMyLocationData` 因 `l.j()==false` 被丢弃；启动后订阅 `LocationRepository.latest`，用 `setMyLocationData`（WGS84）喂导航地图，首个有效 fix 用 `BNMapStatus`（BD09）把相机拉出北京；退出 `externalLocation(false)`。
- `NavActivity.onDestroy`：`restoreCruiseScene("exp-pre-destroy")` → guide 销毁 → `detach(host)` → `restoreCruiseScene("exp-post-destroy")` → `NavSceneRevision.bump()`。**这只能清路线/导航叠加，不能把主屏 TextureMapView 的 POI/2D/手势 scene 复位成样式 A；`MAP-01` 未解决。**
- `NavSceneRevision` 抽为进程级 StateFlow；`BaiduNavSource.stop()` 与实验 Activity 共用同一条复位信号。
- 前端唯一获授权改动：`CruiseContent` 的 `GaugeWithSign` 外包 `AnimatedVisibility`，使用与右上角小地图同源的 `fadeIn(434ms)+scaleIn(620ms, 0.98)` / `fadeOut(300ms)+scaleOut(420ms)`；`SpeedGauge` 布局、字号、字重、颜色未改。

### 29.4 验证与产物

- JVM：**193 / 0 failures / 2 skipped**（188 + 5 条定位质量/合成速度测试）。
- `lintDebug`：**0 errors**。
- `assembleDebug`：**BUILD SUCCESSFUL**。
- 实验包：`D:/1/Velora-exp-nav.apk`；127,485,066 bytes（121.58 MiB）；SHA-256 `5f92eae71f06690cf2b98d6dd8eccc2f779ceae441300a73d0102136cc53810d`。
- 签名：Android Debug 证书 SHA-256 `18fcfbb0c08687a5f5995d56c5a97dfa67d8e2d58005d1d142cb50c3029f31bd`；`dist/Velora-preview-debug.apk` 未覆盖（`e0b34d1e…`）。
- 未执行 `git push`；未真机复测；不能把本轮代码修复写成“已解决”。

### 29.5 复测重点与残余

- 进导航看 `[EXP] externalLocation=true`、`[EXP] naviMap attached/inHost/parent`、`[EXP] map +2s`、`[EXP] first navi fix`；`externalLocation` 未开时 `setMyLocationData` 是 no-op，这是首轮卡北京的代码级原因。
- 退出看 `[SCENE] restore(exp-pre-destroy/post-destroy)`；路线应消失，但主屏仍可能停在样式 B。**真机已确认：独立 NavActivity 没有隔离 native engine，`MAP-01` 未解决。**
- 不再把 `restoreCruiseScene` 写成“场景已复位”；它只清全局路线/导航叠加，控制不了主屏 `TextureMapView` 的 POI/2D/手势 scene。当前约束下无解；不要重建 `TextureMapView`。
- 室内静置速度计应隐藏；若仍出现，记录定位 source/accuracy/satelliteCount 并导出 `nav-trace.log`。
- 前端唯一获授权改动：仅给 `GaugeWithSign` 加入 `AnimatedVisibility` 淡入/缩放/淡出；`SpeedGauge` 布局/字号/字重/颜色未改。定位数据侧用“稳定位置样本 + 合成 GPS 速度 + accuracy 量化 + age-only 不发布 status”降低重组抖动。

## 30. exp/nav-activity 结项与有效代码提纯（2026-11-29）

### 30.1 正式结项：架构硬边界导致失败

- 真机确认：补上 `externalLocation(true)` 后，百度原生 MapView 依然停在北京市；`[EXP]` 定位链路无法改变 guide 地图与主屏 `TextureMapView` 共用 native engine 的事实。
- 真机确认：退出时即使调用 `restoreCruiseScene`，主屏 `TextureMapView` 依然无法从样式 B 恢复样式 A；`restoreCruiseScene` 只能清全局路线/导航叠加。
- **B 方案（独立 NavActivity + ADD_MAP=true + 共享 native engine + 不重建 TextureMapView）对 `MAP-01` 彻底失败。**
- 未来禁止在该方向重蹈覆辙：不得再用独立 `NavActivity`、`externalLocation`、`restoreCruiseScene` 或延迟清理来修 `MAP-01`。如要重启，必须重新立项“独立进程隔离”或“换导航实现”，并重新验收。
- `exp/nav-activity` 不合并；NavActivity 相关实验代码从分支 tip 清理，仅保留 `EXP_NAV_ACTIVITY.md` 归档。

### 30.2 提纯到 main 的有效代码

- `GpsSample`：`satelliteCount/hasSatelliteCount/speedFromGnss`。
- `LocationQuality.canShowSpeed`：FUSED 无卫星/少于 4 颗不显示速度；GPS 无 extras 保留兼容。
- `MultiSourceLocationSource`：缓存 seed 去 speed；稳定位置样本 + 合成 GPS 速度，不再在 FUSED/GPS 间切换整个样本。
- `LocationRepository`：`accuracyM` 5m 量化；`ageMs` 单独变化不发布新 status。
- `CruiseScreen`：仅 `GaugeWithSign` 外包 `AnimatedVisibility`（`fadeIn(434ms)+scaleIn(620ms, 0.98)` / `fadeOut(300ms)+scaleOut(420ms)`）；`SpeedGauge` 布局/字号/字重/颜色未改。
- `LocationQualityTest`：新增 5 条定位质量/合成速度测试。

**未移植**：`NavActivity.kt`、`NavSceneRevision.kt`、Manifest 的 NavActivity、`MapChromeHost` 启动逻辑、`BaiduNavSource.sceneRevision` 共享改动、任何导航场景复位调用。

### 30.3 稳定测试包

- 版本：`2.9.4 / versionCode 36`（测试包，不升版本，不覆盖 `dist/`）
- JVM：**193 / 0 failures / 2 skipped**
- `lintDebug`：**0 errors**
- `assembleDebug`：**BUILD SUCCESSFUL**
- 测试包：`D:/1/Velora-stable-test.apk`；127,483,935 bytes（121.58 MiB）；SHA-256 `e278fe738ce5f0b56f8bdc0bd370b2600e8120f746c00971fba3497377a9c5c9`
- 签名：Android Debug 证书 SHA-256 `18fcfbb0c08687a5f5995d56c5a97dfa67d8e2d58005d1d142cb50c3029f31bd`
- `dist/Velora-preview-debug.apk` 未覆盖，仍为 `e0b34d1e72998a4dbeb6b201199bd514026d5e3c942d423935991de55d165ee6`
- 未执行 `git push`；未真机复测；不能把测试包写成已发布版本。

## 31. v2.9.5(37) 开源发行（2026-11-29）

### 31.1 版本与源码

- `app/build.gradle`：`versionName "2.9.5"`、`versionCode 37`。
- 本地 tag：`v2.9.5`（发布 commit）。
- 文档基线同步：`README.md`、`project-docs/README.md`、`HANDOFF.md`、`DECISIONS_AND_BOUNDARIES.md`、`PRODUCT_REQUIREMENTS.md`、`ARCHITECTURE.md`、`BUG_TRACKER.md`。
- 工作区已清理并提交；未执行 `git push`。

### 31.2 公开发行包

- 路径：`D:/1/Velora-v2.9.5-public.apk`
- 版本：`2.9.5 / versionCode 37`
- 大小：127,239,137 bytes（121.34 MiB）
- SHA-256：`902c81b1a8025f5ba64aea8dae089bcbb137d58f813a3b06b6f2d329a91fc54f`
- 签名：Android Debug 证书 SHA-256 `18fcfbb0c08687a5f5995d56c5a97dfa67d8e2d58005d1d142cb50c3029f31bd`（沿用公开包口径）
- 脱敏：构建时临时清空 `horizon.ak`、`horizon.sk`、`mimo.api.key`，保留 `baidu.map.ak`；构建后 `local.properties` 按原始字节恢复并校验一致。
- 产物扫描：`BAIDU_MAP_AK` 存在；`HORIZON_AK`、`HORIZON_SK`、`MIMO_API_KEY` 为空。
- `dist/Velora-preview-debug.apk` 未覆盖，仍为 2.9.4/36 历史封版。

### 31.3 验证

- JVM：**193 / 0 failures / 2 skipped**
- `lintDebug`：**0 errors**
- `assembleDebug`：**BUILD SUCCESSFUL**
- 未执行百度在线 API 测试；未真机复测 v2.9.5 公开包。

---

## 32. v2.9.5 后续 README 完善与仓库历史脱敏（2026-11-29 ~ 2026-12-01）

- 提交范围：`3f18d96`..`7c0fa00`（10 个文档提交，位于 `v2.9.5` tag `d589dcd` 之后）：
  - `3f18d96`、`6d7b5c9`、`1058669`、`0b8aa5e`、`fd68317`、`7c7a66d`、`10dee6e`、`90610c4`、`f63031f`：更新并收敛根目录 `README.md` 内容、链接（含 `EXP_NAV_ACTIVITY.md`）与表格排版。
  - `7c0fa00`：对 `project-docs/HANDOFF.md`、`POST_2.9.2_IMPLEMENTATION_STATUS.md`、`project-docs/README.md` 与 `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 完成身份信息脱敏，移除原始审计聊天日志并记录 Git 历史重写清理。

---

## 33. 全量四模块 Bug 审计与分批合并（2026-12-04）

### 33.1 背景与合并策略

- 对巡航/定位、核心引擎/服务、导航/地图、零百/UI 四个模块做了全量代码审计，并结合用户真机反馈（导航闲置 2–3 分钟闪退、单指拖动车标瞬间跳回屏幕中间、设置页触摸失效与进入零百闪退、设置页子页返回滚回顶部），拆分为 **6 个单主题小批提交** 逐批验证合入 `main`（完整审计备份分支 `backup/full-audit-20261203` 留存本机）。

### 33.2 六批实际提交清单

1. **`09d23d3` `fix(nav): restore browse map on exit, hide alt bubbles, add Glide 4, fix nav camera/drag/overview and turn/lane/voice mapping`**
   - **BNGlide4 闲置闪退修复（真机定位）**：新增 `com.github.bumptech.glide:glide:4.16.0`（`app/build.gradle`）并在 `NaviSdkDependencyTest` 锁定，修复导航闲置约 2–3 分钟时 `RGFullViewBtn` 触发 `NoClassDefFoundError: com.bumptech.glide.request.RequestOptions` 导致 SDK 静默 `System.exit(10)`。
   - **退出导航底图复位修正**：反汇编确认旧代码传给 `NavMapManager.handleMapThemeAndScene(1)` / `setNaviMapMode(1)` 的 `1` 实为专业导航态而非浏览态；改为传 `0`（`NAVI_MAP_MODE_BROWSE`），补齐 `removeNaviMapListener()`、`handleRoadCondition(0)`、`NavMapModeManager.restoreMapMode()`、`BNRouteGuider.setBrowseStatus(true)`，并在 `restoreTextureMapController` 中调用 `MapController.forceSetMapThemeScene(theme, 0, Bundle)` + `setMapControlMode(DEFAULT)`。
   - **导航中单指拖动与相机修复（真机定位）**：不再在 `selfPan` 中调公开 `BaiduMap.setMapStatus(newLatLng)`（会抹掉百度原生 `yOffset` 导致车标瞬间跳到屏幕正中）；改为通过 `BNRouteGuider.setBrowseStatus(true)` + `MapController.mapStatus` 保留 `yOffset` 平移，抬手后延迟 `setBrowseStatus(false)` 交还原生居中；保持 `setAutoScale(true, 0)` 开启以维持车道级缩放；总览退出同步恢复 `setBrowseStatus(false)` 与 `fullView(false)`。
   - **备选气泡/转向/车道/播报**：导航期间关闭 `setMultiRouteEnable(false)` 并清理 6 个原生气泡层；完善 `LaneDrawableMapper` 与 `NavVoiceText` 映射并补齐 `NavMappersTest`、`NavVoiceTextTest`。
2. **`287d06b` `fix(cruise,settings): parse HTTP api_cruise lane_info, fix interval ring limit, preserve Settings scroll position`**
   - 解析 HTTP `api_cruise` `lane_info` 位掩码（`BaiduDtos`/`BaiduMappers` + `BaiduMappersTest`）；
   - 修复 `CruiseViewModel` 区间平均圆盘限速来源与状态；
   - 修复设置页返回后滚动位置重置问题。
3. **`c33ea81` `fix(cruise): fix interval midpoint exit/length, stale cameraSpeedLimit, and quota rate-limit/classification`**
   - 修复 `IntervalTracker` 区间中点退出与长度计算、`BaiduCruiseProvider` 残留 `cameraSpeedLimit` 清理、`CruiseRequestPolicy` / `ServiceFailurePolicy` 配额限流与错误分类，并补齐单测。
4. **`d62a4a2` `fix(nav): thread-safe NavTrace, leak-free TtsPlayer, isolated search queries, and NavHud state/camera labels`**
   - `NavTrace` 线程安全加固；`TtsPlayer` 释放与防泄漏；`NavSearchScreen` 查询隔离；`NavHud` 状态与电子眼标签修正。
5. **`2bf7921` `fix(core): harden horizon/lamp/location concurrency, SecretStore recovery, CruiseService FGS, AppGraph, MainActivity, and BeepPlayer`**
   - `BaiduHorizonProvider` / `LampDynamicClient` / `LampProbeClient` / `LocationRepository` / `MultiSourceLocationSource` 并发与生命周期加固；
   - `SecretStore` Keystore 损坏自愈与 `backup_rules.xml` / `data_extraction_rules.xml` 排除加密凭据备份；
   - `CruiseService` Android 14+ 前台服务加固；`AppGraph`、`MainActivity`（`uiMode` 配置变更与权限重检）、`BeepPlayer`、`CameraTrace` 加固。
6. **`0b18a2c` `fix(accel,ui): fix accel session tick/timestamps/store, gate idle blink animations, fix portrait overlap, font-scale clipping, and settings touch bleed`**
   - 修复 `AccelViewModel` 属性声明晚于 `init {}` 引起的冷启动 NPE，修正计时 tick/时间戳/存储与 `AccelSpeedFilter`/`ZeroHundredSession`；
   - 门控闲置闪烁动画（`SpeedGauge`、`IntervalAvgCircle`、`TrafficLightCapsule`、`StatusBadge`），修复竖屏重叠与大字号裁切；
   - 设置页容器采用 `.pointerInput(Unit) {}` 阻断点击穿透到底层地图，同时避免消费 `PointerEventPass.Final` 破坏子控件点击/滚动。

### 33.3 验证与产物

- JVM：**204 / 0 failures / 2 skipped**；`lintDebug` **0 errors**；`assembleDebug` 成功。
- 阶段产物：`D:/1/Velora-batch4-final-debug.apk`（SHA-256：`945BB7B9...`，`dist/Velora-preview-debug.apk` 未覆盖）。
- 状态：代码与单测通过，**待真机完整道路复测**。

---

## 34. 设置页简洁重排与独立原生 Activity 化（2026-12-04）

### 34.1 背景与排查

- 用户反馈两点：
  1. 原设置页分组零散且小字注释过多，需要在底部「关于」加入项目 GitHub 链接（`https://github.com/zouhhx/Velora`）；
  2. 设置页与「数据服务与密钥」使用 Compose `AnimatedVisibility` 浮层时，进出动画比零百加速/诊断页卡顿掉帧且手感不一致。
- 根因确认：
  - 零百加速与两个诊断页是独立 Android `Activity`，转场由 WindowManager + SurfaceFlinger 硬件合成并暂停底层地图 OpenGL 渲染；
  - 设置页内嵌在 `CruiseScreen` 上方，首帧需在主线程冷组合设置树，同时底层带 `CompositingStrategy.Offscreen` + `DstOut` 蒙版的 `TextureMapView` 每帧持续合成；且 `SecurityCodeRow` 原在 UI 线程同步调用 `PackageManager.getPackageInfo` + SHA-1 计算。

### 34.2 提交清单与改动

- `1e35c78`：统一设置页与子页横滑过渡、重构分组卡片排版、底部「关于」新增可点击 GitHub 开源项目链接。
- `6b5f56d`：按用户“简洁风格”要求移除所有冗余小字副标题与卡片底部注释，统一单行列表节奏。
- `7c3e353`：曾先将 Compose 横滑时长与曲线调至 `450ms` 尝试对齐，但真机复测仍存在掉帧与手感差异。
- `c6b614b`：**最终架构方案**——新增 `SettingsActivity` 与 `DataServicesActivity`（`ui/screen/SettingsActivity.kt`，注册于 `AndroidManifest.xml`，配日夜自适应底色 `Theme.SpeedLimitMeter.Page` 与高刷请求），移除 `CruiseScreen` / `SettingsScreen` 内嵌浮层；在 `SettingsRepository` 缓存 `latest` 消除首帧开关闪烁；在 `AppSigningInfo` 内存缓存 SHA-1 并在 `SecurityCodeRow` 中改用 `Dispatchers.IO` 异步加载。

### 34.3 验证与产物

- JVM：**204 / 0 failures / 2 skipped**；`lintDebug` **0 errors**；`assembleDebug` 成功。
- 产物：`D:/1/Velora-settings-ui-debug.apk`（SHA-256：`7A03EF8C0858E7ACE082686A0ECEAC7070FE8C27A35868CD1CAC4FB2234B6B9F`，并已上传 Google Drive `1XvW_WRK855R27m3OkSP1TFRsAMdfYlY6`）。
- 状态：代码与构建通过，**待真机确认转场丝滑度与滚动位置保持**。

---

## 35. 百度 SDK 9.0.2 日夜机制排查与全局外观模式 + 导航夜间防眩目（2026-12-04）

### 35.1 百度 SDK 字节码排查结论（`BaiduMapSDK_Map-Navi:9.0.2` + `carnavi:9.0.2`）

之前设置「导航地图夜间模式」仍呈白色底板的真实原因（经 `javap` 反汇编确认）：

1. **底图控制链断开（核心根因）**：旧代码仅调用 `BNMapController.setDayNightMode(STYLE_NAV_NIGHT = 5)`，该接口仅作用于导航图层/天空盒；真正把底图切黑的是底图主题 ID **`21`**（`BMThemeMode.MapThemeModeDark`，白天为 **`1`** `BMThemeMode.MapThemeModeDefault`），由 `BaiduMap.setMapThemeMode(BMThemeMode)` 与 `MapController.switchDayOrDarkTheme(21/1, isDark)` 驱动。因 Velora 使用 `ADD_MAP = false` 自托管 `TextureMapView`，导航 SDK 内部 `com.baidu.baidunavis.maplayer.a.a(boolean)` 访问不到自建 `TextureMapView`，底图始终停在默认 `theme = 1`。
2. **未调用官方导航日夜设置接口**：从未调用 `BaiduNaviManagerFactory.getProfessionalNaviSettingManager().setDayNightMode(mode, 0)`（`DAY_NIGHT_MODE_AUTO = 1`、`DAY_NIGHT_MODE_DAY = 2`、`DAY_NIGHT_MODE_NIGHT = 3`，写入 `BNSettingManager` 供 `BNAutoDayNightHelper` 驱动），也未调用 `BNMapController.setNightMode(boolean)`。
3. **`setMapType` 重置底图主题**：反汇编 `BaseMapInner` 证实 `BaiduMap.setMapType(MAP_TYPE_NORMAL)` 内部会写回 `MapController.setMapTheme(1, Bundle)`；且旧 `restoreTextureMapController` 写死了 `MAP_THEME_NORMAL = 1`。

### 35.2 实际改动（commit `9db33d5`）

- **主题策略与单测**：新增 `ui/theme/ThemePolicy.kt` 与 `ThemePolicyTest.kt`（6 条单测），将设置项由「导航地图日夜」升级为全局 **「外观模式」**（`跟随系统` / `浅色模式` / `深色模式`，自动迁移旧 `map_day_night` 键 `"day"`/`"night"`）：
  - **深色模式**：全天强制软件全局 UI 深色 + 百度底图深色 + 导航强制 `DAY_NIGHT_MODE_NIGHT (3)`。
  - **浅色模式**：全局 UI 保持浅色；进入导航后启用 `DAY_NIGHT_MODE_AUTO (1)` 夜间防眩目——白天浅色，夜晚（优先响应百度 `onDayNightChanged`，初始/兜底按本地 `18:00–06:00` 并按分钟刷新）自动切换导航底图、导航引擎与 `NavHud` 为深色；退出导航立刻还原浅色。
  - **跟随系统**：随系统深浅色切换；系统在夜晚仍为浅色时，进入导航同样触发夜间深色防眩目。
- **地图与导航控制链**：
  - `MapSceneController.applyMapTheme(view, dark)` 同时调用 `BaiduMap.setMapThemeMode(BMThemeMode.MapThemeModeDark / Default)` 与 `MapController.switchDayOrDarkTheme(21/1, dark)`；
  - `MapSceneController.applyNaviDayNight(dark, autoMode)` 调用 `getProfessionalNaviSettingManager().setDayNightMode(...)` + `BNMapController.setNightMode(dark)` + `setDayNightMode(STYLE_NAV_NIGHT/DAY)`；
  - `MapScreen` 在 `setMapType(MAP_TYPE_NORMAL)` 后、首帧回调、`darkMap` 变化及退出导航复位时均重新应用 `applyMapTheme`；
  - `BaiduNavSource` 暴露 `sdkNightMode` 并在 `onDayNightChanged` 中区分自动防眩目（联动同步）与强制深色（锁定重申）。
- **全局深色适配与硬编码修复**：
  - `MainActivity`、`SettingsActivity`、`DataServicesActivity`、**`AccelActivity`**（移除旧版硬编码 `darkTheme = false` 与浅色状态栏）全部接入全局 `appearanceMode`，实时同步窗口背景色与状态栏/导航栏图标对比度；
  - `Theme.kt` 补全 Material3 `surfaceContainerHigh`/`surfaceVariant`/`onSurfaceVariant`/`outline`；
  - `NavSearchScreen.kt` 修正「开始导航」蓝底按钮文字为 `Color.White`。

### 35.3 验证与待真机验证清单

- **自动化**：JVM **210 / 0 failures / 2 skipped**；`lintDebug` **0 errors**；`assembleDebug` 成功。
- **最新测试包**：`D:/1/Velora-theme-night-nav-debug.apk`（SHA-256：`A1B0B4BBC720D2874C86006D02BD89503D5DA0701A6FFD40BCC9EFF3B9BCEDC2`；`dist/Velora-preview-debug.apk` 未覆盖）。
- **待真机验证清单（以下均属“代码已改，待真机”，尚未签收）**：
  1. **外观模式切换与冷启动恢复**：设置页切换 `深色模式` / `浅色模式` / `跟随系统` 立即生效；杀进程重启后保持上次选择；主页/设置页/数据服务页/零百加速页/搜索页/弹窗无硬编码白底或低对比度文字。
  2. **深色模式白天导航**：白天切 `深色模式` 进入导航，确认百度底图真正呈深色底板（不再白底），退出导航后巡航地图保持深色。
  3. **浅色/浅色系统夜间防眩目**：将手机时间设为 18:00–06:00（或夜间实测），在 `浅色模式` 下软件与巡航地图保持浅色；进入导航自动切深色底图 + 深色 `NavHud` + 浅色状态栏图标；退出导航立即恢复浅色。
  4. **独立 Activity 转场流畅度**：地图 ↔ 设置 ↔ 数据服务 / 零百加速 / 诊断页均与原生转场一致且不掉帧，返回设置页保持滚动位置。
  5. **全量修复回归**：退出导航后底图 POI 与单指拖动恢复、导航中单指拖动不瞬移跳中、无备选气泡、导航闲置 >3 分钟不闪退、HTTP 巡航车道与区间平均圆盘、设置页 GitHub 链接跳转。
