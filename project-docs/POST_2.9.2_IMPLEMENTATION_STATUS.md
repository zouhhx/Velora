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

## 5. 全量 VA 索引（59 条）

| VA | 原报告标题 | 原判 | 当前状态 | 版本/提交 | 说明 |
|---|---|---|---|---|---|
| VA-N01 | 初始化失败后的请求可能永久等待 | A/P1 | 尚未开始 | — |  |
| VA-N02 | guide创建失败缺少场景回滚 | A/P1 | 尚未开始 | — |  |
| VA-N03 | 停止链前序异常会跳过最终destroy | A/P1 | 尚未开始 | — |  |
| VA-N04 | 旧延迟命令可作用于新导航场景 | B/P1 | 尚未开始 | — |  |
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
| VA-P01 | HTTP旧道路与轨迹缺少完整失效语义 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b, 5290ed6 | B1 startCruise 清旧会话；B2 补 stopCruise、空样本显式 reset、最后可信点超 5s 失效、网络取消与迟到响应拒收。未真机。 |
| VA-P02 | 取消HTTP协程不阻止在途同步请求回写 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6 | BaiduCruiseApi 持有并取消真实 OkHttp Call；Provider 用 runGeneration/dataGeneration 拒收旧响应。BaiduCruiseApiTest 验证取消；Provider 迟到响应集成测试仍缺。 |
| VA-P03 | HTTP响应与GPS重算的读改写可能互相覆盖 | B/P1 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6 | HTTP 响应提交与 GPS 重算在 roadLock 下串行化；避免旧 current.copy 覆盖刚到的相机/区间。无并发 instrumentation 测试，待真机/集成。 |
| VA-P04 | MergedProvider内部collector没有明确终结边界 | B/P3 | 尚未开始 | — |  |
| VA-P05 | Horizon连接回调未核对socket代际 | B/P1 | 尚未开始 | — |  |
| VA-D01 | 当前路限速、点位限速和区间限速共用字段 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6 | 产品语义已确认并落地：道路限速、摄像头限速、区间限速分别用 speedLimit/cameraSpeedLimit/intervalSpeedLimit；HTTP 摄像头限速不再填充道路限速；HUD 限速牌与电子眼胶囊分别取值；区间平均用 intervalSpeedLimit。 |
| VA-D02 | 跨源拼装没有对象和字段新鲜度一致性 | A/P0 | 部分解决 | post-2.9.2 / 5290ed6 | 已按对象/来源拆分限速字段，cameraSpeedLimit 跟随 cameraSource，intervalSpeedLimit 跟随 interval 来源；但 timestamp/confidence 仍取 max、valid OR、route_id/linkId 仍混合、字段级新鲜度仍未建立。 |
| VA-D03 | Horizon非测速摄像头可遮掉HTTP测速提醒 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b | MergedBaiduProvider 的摄像头源改按“是否存在测速相机”选择；非测速 Horizon 列表不再遮蔽 HTTP 测速提醒。B2 的字段拆分触及同一文件，仍未真机。 |
| VA-C01 | HTTP附近摄像头被解释成前方摄像头 | A/P0 | 尚未开始 | — | 先取证：需经过点前后原始 camera_list、弯道/平行路数据。 |
| VA-I01 | 正常HTTP刷新覆盖整段区间累计 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b | BaiduCruiseProvider 在 HTTP 刷新时按端点身份保留区间累计；startCruise 清空上一行程状态。仍缺真实跨 30s 刷新/跨 link 路测。 |
| VA-I02 | 起终点未配对且跨link长度公式错误 | A/P0 | 尚未开始 | — | 先取证：需 API 端点语义与跨 link 区间原始数据。 |
| VA-I03 | 区间积分把缺速度/缺测时段当成可计算观测 | A/P0 | 等待产品决策 | — | 需先定缺速度/缺测时段的平均速度策略。 |
| VA-I04 | NONE配合区间终点被显示为0m后进入区间 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | CruiseViewModel 的区间文案改由 interval.phase 驱动；phase=NONE 不再显示“进入区间 0m”。需真机确认胶囊图标/文案一致性。 |
| VA-I05 | 最近普通摄像头可隐藏活动区间 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b | 区间 inside 不再依赖最近摄像头类型；B2 起平均判定改用 intervalSpeedLimit。仍需真机视觉确认。 |
| VA-L01 | 灯候选和缓存不足以证明属于眼前路口 | D/P0 | 尚未开始 | — | 先取证：需 static/dynamic 原始候选、路口视频与 link/方向。 |
| VA-L02 | 缺失或不一致时间戳使巡航灯无法可靠判龄 | B/P1 | 尚未开始 | — |  |
| VA-L03 | 导航灯在HUD重组时重建时间锚点与固定距离 | A/P1 | 尚未开始 | — |  |
| VA-G01 | 位置GOOD与道路匹配置信度之间缺少第二道校验 | D/P0 | 尚未开始 | — | 先取证：需原始 path/link/probability/dir/elevated 与真实道路。 |
| VA-G02 | 缺失航向/精度被默认数值掩盖 | B/P1 | 尚未开始 | — |  |
| VA-G03 | 旧定位重发被赋新时间，匹配回包龄期不等于采样龄期 | B/P1 | 尚未开始 | — |  |
| VA-F01 | 重新搜索后返回会恢复旧pendingStart并启动新目的地 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6 | NavStartGate 单次 token；重新打开搜索、页面返回、live=false 均取消旧 pendingStart；新目的地生成新 token。NavStartGateTest 覆盖旧 token 失效。 |
| VA-F02 | 启动等待内开启演示造成真实导航/演示双有效 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 5290ed6 | 开启演示取消 pendingStart；退出 HUD/系统返回同时清理 demo 与真实 guide；防止双有效。需 UI 自动操作/真机验证 320ms 窗口。 |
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
| VA-E02 | 测试覆盖与高风险运行链不匹配 | A/P3 | 部分解决 | post-2.9.2 / 930784b, 5290ed6 | B1 新增 5 条数据链测试，B2 新增 7 条（BaiduCruiseApi 1、BaiduMappers 1、NavStartGate 3、RoadDataMerger +2）。总计 125 tests/0 failures/2 skipped。导航/Compose/真实 SDK 回调仍缺自动化。 |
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

## 6. 未处理 / 待决策 / 待验证（摘要）

- **下一批候选**：VA-C01（HTTP 前向过滤，需道路取证）、VA-I02（跨 link 区间配对）、VA-I03（缺速度产品口径）、VA-P04/P05（Provider 并发/连接代际）、VA-N01–N08（导航生命周期与回调归属）。
- **仍需真机/道路**：B1/B2 所有“代码已修改，等待验证”项；VA-O01/O02；VA-C01、I02、L01、G01/G02/G03、F04/F07/F08/F10。
- **等待产品决策**：VA-I03（缺测平均速度策略）、VA-O04（搜索排序策略）。
- **暂缓/已接受**：VA-O03。
- **已撤回**：VA-R01–R07。

## 7. 新问题

- B2 未新增 VA 编号。
- 实现备注：
  - `intervalSpeedLimit` 目前按“最近的区间起/终点相机 speed_limit”取值，仍缺少真正的 section ID 配对；跨 link/多区间场景需路测确认。
  - VA-I04/I05 的胶囊图标仍由 `road.cameraType` 决定，可能出现“测速图标 + 区间文案”的视觉不一致；已记录为待真机视觉确认。
  - Provider 的 generation/lock 机制缺少 instrumentation 集成测试；不把编译通过等同于并发正确性已验证。

## 8. 下次核对清单

- [ ] 逐项确认 B1/B2 的 15 个代码修改 VA + 2 个部分解决 VA 是否有真机/道路证据；没有则保持当前状态。
- [ ] 对照总报告检查是否有 VA 被遗漏或重复；本文件表格应始终为 59 行。
- [ ] 每次提交后更新对应 VA 的 commit、测试与缺口。
- [ ] 发版前核对：已解决项是否有验收依据；部分解决项是否仍保留剩余路径；未处理项是否明确。
