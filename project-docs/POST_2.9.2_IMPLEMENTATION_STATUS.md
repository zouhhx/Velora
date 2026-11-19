# POST_2.9.2_IMPLEMENTATION_STATUS.md

> 从 **v2.9.2** 起的长期累计实施记录。不是 v2.9.3 专属文件，后续版本继续在本文件追加，不重建、不清空。
>
> 代码基准：起始 `main` / `v2.9.2` HEAD `6cbbb45`，应用代码基线 `bbdc2a6`，`versionCode=34`。
>
> 问题基准：[`VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`](VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md)。通过 `VA-*` 编号逐一对应。
>
> 最近更新：2026-11-19。**代码修改不等于问题解决；未执行的测试不记为通过。**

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

## 6. 全量 VA 索引（59 条）

| VA | 原报告标题 | 原判 | 当前状态 | 版本/提交 | 说明 |
|---|---|---|---|---|---|
| VA-N01 | 初始化失败后的请求可能永久等待 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 57452d5 | init 失败/同步异常复位 initStarted、naviInited、pendingPlan，并回调 pendingPlanResult(false)；下一次显式 attach/plan 可重试，不做自动无限重试。SDK 重初始化语义需真机。 |
| VA-N02 | guide创建失败缺少场景回滚 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 57452d5 | startGuide 失败统一 failGuideStart()：恢复显示开关/巡航场景、清 App 侧 View/active 标记；不盲调部分初始化 manager 的完整生命周期。SDK onCreate 失败语义需真机。 |
| VA-N03 | 停止链前序异常会跳过最终destroy | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 57452d5 | stop 保留 manager 句柄直到最终 onDestroy；onPause/onStop/onDestroy 分别 runCatching；removeNaviListener；空 manager 也执行共享场景恢复。静态 SDK 无法 JVM 单测，需真机异常注入。 |
| VA-N04 | 旧延迟命令可作用于新导航场景 | B/P1 | 部分解决 | post-2.9.2 / 57452d5 | 600ms verify 现在检查 guideActive，避免作用到新会话；旧 pin/fullView 延迟任务和其他跨会话归属尚未完整处理，不标为全部解决。 |
| VA-N05 | 算路和选路完成结果缺少请求归属 | B/P1 | 尚未开始 | — |  |
| VA-N06 | guide回调的状态复合更新与线程边界不完整 | B/P1 | 尚未开始 | — |  |
| VA-N07 | 宿主销毁后缺少显式detach边界 | B/P2 | 尚未开始 | — |  |
| VA-N08 | TTS停止语义与网络取消未绑定导航结束 | B/P2 | 尚未开始 | — |  |
| VA-N09 | 导航仲裁状态未作为combine输入 | A/P2 | 代码已修改，等待验证 | post-2.9.2 / 930784b | CruiseViewModel 把 _navActive 纳入 combine；需静止/无新定位场景真机。 |
| VA-M01 | 同一TextureMapView有两个销毁所有者 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | MapScreen 为 TextureMapView 增加一次性 destroy 标记；需 20 次预览/导航循环与 View 计数。 |
| VA-M02 | 双地图预览与共享native引擎的实际兼容性 | C/P2 | 尚未开始 | — |  |
| VA-M03 | 退出搜索预览不等于取消预览路线 | A/P2 | 尚未开始 | — |  |
| VA-M04 | 定位失效阻断Polyline删除并保留旧位置Marker | A/P2 | 代码已修改，等待验证 | post-2.9.2 / 930784b | MapScreen 先同步路线再处理定位早退，删旧 Marker/Polyline；需关闭 GPS/隧道真机。 |
| VA-S01 | 搜索序号和销毁没有覆盖全部异步出口 | B/P2 | 尚未开始 | — |  |
| VA-P01 | HTTP旧道路与轨迹缺少完整失效语义 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, 5290ed6, a33f1e7 | B1/B2 完成 start/stop、空样本、超 5s、网络取消与迟到响应拒收；B3 新增 5 条 Provider 生命周期测试覆盖 stop 后迟到响应、stop→restart、短定位中断、显式 reset、字段保持。未真机。 |
| VA-P02 | 取消HTTP协程不阻止在途同步请求回写 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6, a33f1e7 | 真实 OkHttp Call 取消 + run/data generation；B3 用可控 FakeApi 验证“取消/停止后响应仍返回”与 restart 旧响应不覆盖新会话。 |
| VA-P03 | HTTP响应与GPS重算的读改写可能互相覆盖 | B/P1 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6, a33f1e7 | roadLock 串行化 HTTP 提交与 GPS 重算；B3 测试覆盖 GPS 重算后 cameraSpeedLimit/intervalSpeedLimit 不丢失。仍缺多并发 instrumentation 压力测试。 |
| VA-P04 | MergedProvider内部collector没有明确终结边界 | B/P3 | 尚未开始 | — |  |
| VA-P05 | Horizon连接回调未核对socket代际 | B/P1 | 尚未开始 | — |  |
| VA-D01 | 当前路限速、点位限速和区间限速共用字段 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6, a33f1e7 | 道路/摄像头/区间限速三字段独立；B3 增加失效源不得贡献限速、摄像头、timestamp、confidence 的守卫与测试。HUD/胶囊静态接线已核对，真机 UI 未验证。 |
| VA-D02 | 跨源拼装没有对象和字段新鲜度一致性 | A/P0 | 部分解决 | post-2.9.2 / 5290ed6, a33f1e7 | B3 进一步统一 identitySource、cameraSource、intervalSource，失效源不再混用字段；但真实按字段独立时间戳/新鲜度、route_id/linkId 语义归一化仍未建立，故仍为部分解决。 |
| VA-D03 | Horizon非测速摄像头可遮掉HTTP测速提醒 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, a33f1e7 | 非测速 Horizon 列表不再遮蔽 HTTP 测速提醒；B3 又加入“失效源不得贡献字段”的守卫，触及同一合并器。仍未真机。 |
| VA-C01 | HTTP附近摄像头被解释成前方摄像头 | A/P0 | 尚未开始 | — | B3 未实现前向过滤：需先取得经过点前后原始 camera_list、path/link/angle 与弯道/平行路样本，避免凭 0° 航向或直线距离编造过滤规则。 |
| VA-I01 | 正常HTTP刷新覆盖整段区间累计 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, a33f1e7 | HTTP 刷新按端点身份保留区间累计；startCruise 清空上一行程。B3 新增生命周期测试覆盖迟到响应、restart、短时保持和显式失效。仍缺真实跨 30s 刷新路测。 |
| VA-I02 | 起终点未配对且跨link长度公式错误 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 57452d5 | 起终点按“最近起点 + 其后最近终点”配对；同 link 用 offset 差，跨 link 用 end.distance - start.distance 线性近似，删除错误的距离求和。新增 2 条测试。弯路/多区间/真实端点语义仍需路测。 |
| VA-I03 | 区间积分把缺速度/缺测时段当成可计算观测 | A/P0 | 等待产品决策 | — | 需先定缺速度/缺测时段的平均速度策略。 |
| VA-I04 | NONE配合区间终点被显示为0m后进入区间 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b, 5290ed6, 57452d5 | 区间文案由 phase 驱动；phase=NONE 不再显示“进入区间 0m”。B3 区间字段拆分后图标/文案一致性仍需真机。 |
| VA-I05 | 最近普通摄像头可隐藏活动区间 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, 5290ed6, 57452d5 | 活动区间不再依赖最近摄像头类型；平均判定改用 intervalSpeedLimit。B3 起跨 link 长度改为距离差。仍需真机视觉与路测。 |
| VA-L01 | 灯候选和缓存不足以证明属于眼前路口 | D/P0 | 尚未开始 | — | 先取证：需 static/dynamic 原始候选、路口视频与 link/方向。 |
| VA-L02 | 缺失或不一致时间戳使巡航灯无法可靠判龄 | B/P1 | 尚未开始 | — |  |
| VA-L03 | 导航灯在HUD重组时重建时间锚点与固定距离 | A/P1 | 尚未开始 | — |  |
| VA-G01 | 位置GOOD与道路匹配置信度之间缺少第二道校验 | D/P0 | 尚未开始 | — | 先取证：需原始 path/link/probability/dir/elevated 与真实道路。 |
| VA-G02 | 缺失航向/精度被默认数值掩盖 | B/P1 | 尚未开始 | — |  |
| VA-G03 | 旧定位重发被赋新时间，匹配回包龄期不等于采样龄期 | B/P1 | 尚未开始 | — |  |
| VA-F01 | 重新搜索后返回会恢复旧pendingStart并启动新目的地 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6, a33f1e7 | NavStartGate 单次 token；B3 增加“重开搜索取消旧意图、新目的地获得新 token”测试。320ms UI 自动操作/真机仍缺。 |
| VA-F02 | 启动等待内开启演示造成真实导航/演示双有效 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6, a33f1e7 | 演示与 pendingStart 互斥；HUD/系统返回同时清理 demo 与真实 guide。B3 未增加 Compose instrumentation 测试，需真机验证 320ms 窗口。 |
| VA-F03 | Activity停止收集UI状态后MiMo没有新导航输入 | A/P1 | 尚未开始 | — |  |
| VA-F04 | 偏航成功未显式同步App路线几何 | B/P0 | 尚未开始 | — | 先取证：需 SDK 偏航回调序列与 route hash。 |
| VA-F05 | 第二次导航相同首值被旧去重缓存吞掉 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | BaiduNavSource.stop() 重置 lastSpeed/lastLimit；需第二次导航真机。 |
| VA-F06 | GPS样本停止时通知不随速度能力过期 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | CruiseService 通知改为 latest + status 组合；需锁屏/停止 GPS 真机。 |
| VA-F07 | 粗定位升级精确定位后旧订阅不补注册 | B/P2 | 尚未开始 | — |  |
| VA-F08 | 早期总览指令被较早排队的启动相机任务覆盖 | B/P2 | 尚未开始 | — |  |
| VA-F09 | 搜索页内返回与系统返回处理不同层级 | A/P2 | 尚未开始 | — |  |
| VA-F10 | guide布局启动任务未核对宿主RESUMED | C/P1 | 尚未开始 | — |  |
| VA-F11 | 联网恢复不等于搜索和语音恢复，TTS失败也被去重 | B/P2 | 尚未开始 | — |  |
| VA-E01 | 退役网关与实验入口仍增加维护成本 | A/P3 | 尚未开始 | — |  |
| VA-E02 | 测试覆盖与高风险运行链不匹配 | A/P3 | 部分解决 | post-2.9.2 / 930784b, 5290ed6, a33f1e7, 57452d5 | B3 新增 9 条测试（ProviderLifecycle 5、IntervalTracker +2、NavStartGate +1、RoadDataMerger +1）；累计 134 tests/0 failures/2 skipped。导航/Compose/真实 SDK 回调仍缺自动化。 |
| VA-E03 | 旧directAk可覆盖新构建默认而缺少可见修正入口 | B/P2 | 尚未开始 | — |  |
| VA-O01 | 导航退出仍有图层、图钉、配色或比例尺残留 | C/P1 | 等待设备或真实道路验证 | — | 用户已记录现象；根因未核，需图层来源/返回值/时序证据。 |
| VA-O02 | 同进程第二次导航严重卡顿 | C/P1 | 等待设备或真实道路验证 | — | 用户已记录现象；需第一/第二次 heap/GPU/帧时间对照。 |
| VA-O03 | 导航显示开关与默认比例尺未达到用户预期 | C/P2 | 暂缓处理 | — | 部分结果用户已接受；当前不作为数据链首批。 |
| VA-O04 | 搜索排序的近处优先未符合用户反馈 | C/P2 | 等待产品决策 | — | 需先定距离/相关度与跨城保留策略。 |
| VA-R01 | 撤回“双View必然错误，应直接合并地图” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R02 | 撤回“所有不可用定位都立即清空道路数据” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R03 | 撤回“必须完整sessionId状态机/SDK无取消只能排队” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R04 | 撤回“600ms verify就是所有第二次卡顿的根因” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R05 | 撤回“TTS每次导航永久泄漏一只player/就是卡顿主因” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R06 | 收紧“无scope.cancel必然永久泄漏”及disconnect直接永久取消建议 | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R07 | 排除“没有manager/active=false就代表共享场景已经干净” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |

## 7. 未处理 / 待决策 / 待验证（摘要）

- **下一批候选**：VA-C01（需原始摄像头列表/方向/道路证据）、VA-I03（缺速度产品口径）、VA-P04/P05（Provider 生命周期与连接代际）、VA-N05–N08（算路归属、回调线程、宿主 detach、TTS 网络取消）、VA-M02/M03/S01（双地图兼容、预览路线、搜索异步出口）。
- **仍需真机/道路**：B1/B2/B3 所有“代码已修改，等待验证”项；VA-O01/O02；VA-C01、I02、L01、G01/G02/G03、F04/F07/F08/F10。
- **等待产品决策**：VA-I03、VA-O04。
- **暂缓/已接受**：VA-O03。
- **已撤回**：VA-R01–R07。

## 8. 新问题

- B3 未新增 VA 编号。
- 实现备注：
  - `intervalSpeedLimit` 仍按最近的区间起/终点相机取值，缺少真正 section ID；跨 link/多区间需路测。
  - `VA-N04` 仅补了 600ms verify 的 `guideActive` 守卫；旧 pin/fullView 延迟任务未做完整归属治理。
  - Provider 生命周期测试是 JVM 可控时序，不替代真机网络、SDK 回调和功耗/性能验证。
  - `CruiseRoadApi` 接口、`scope/nowMs/pollIntervalMs` 注入仅作测试接缝，生产默认行为不变。

## 9. 下次核对清单

- [ ] 对照总报告检查 59 行索引未被遗漏或重复。
- [ ] 给 B3 的 I02/N01–N03 补真机异常注入和跨 link 区间路测；没有证据前保持“代码已修改，等待验证”。
- [ ] 设计 VA-C01 的原始 camera_list 采集格式，再决定是否实现前向过滤。
- [ ] 为 F01/F02 增加 Compose UI 自动操作或至少真机 320ms 窗口验证。
- [ ] 每次提交后更新对应 VA 的 commit、测试与缺口；发版前区分“代码改好”和“主症状消失”。
