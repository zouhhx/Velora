# Velora v2.9.2 第一至第四轮独立技术审查总报告

> 编制日期：2026-11-19。性质：长期技术交接记录，不是修复完成报告，也不是下一版本开发授权。
>
> 唯一代码基准：`D:/1/SpeedLimitMeter`，`main` / `v2.9.2`，HEAD `6cbbb4537834d70f142f0d7994d004ef863e6fa6`；应用代码基线 `bbdc2a6`；`versionName=2.9.2`、`versionCode=34`。
>
> 本报告保留四轮审查的事实、推理、修正、条件和验证缺口。**代码存在、静态路径成立、真实故障发生、根因已经确定，是四种不同的结论。**

## 阅读导航

1. [项目与审查概况](#part1)
2. [项目架构与关键数据流](#part2)
3. [第一轮：架构与生命周期审查记录](#part3)
4. [第二轮：结论复核与最小改造边界](#part4)
5. [第三轮：驾驶数据正确性审查记录](#part5)
6. [第四轮：端到端场景审查记录](#part6)
7. [跨轮次问题关联](#part7)
8. [完整问题清单](#part8)
9. [现有正确设计与保护机制](#part9)
10. [后续开发路线](#part10)
11. [未完成和待验证事项](#part11)
12. [新主开发模型接手指南](#part12)

<a id="part1"></a>
## 第一部分：项目与审查概况

### 1.1 项目基准与本次核验

Velora 是 Android 驾驶辅助应用，包名仍为 `com.zouhu.speedlimit`。核心是当前道路限速、测速电子眼、区间测速、红绿灯、地图和导航 HUD，不是自研地图引擎。

编制时进行了以下有限核验，没有扩展第五轮审查：

- `git status --short`：新建本报告前工作区干净。
- `git log -1`、`git tag --points-at HEAD`：HEAD 为上述文档提交，标签为 `v2.9.2`。
- `git diff bbdc2a6..HEAD -- app backend`：无应用/后端代码差异。因此四轮读取的核心实现仍对应当前基线；HEAD 不是 `bbdc2a6` 本身，不能混写。
- 构建配置：[app/build.gradle:26–41](../app/build.gradle#L26-L41) 确认版本、包名和构建注入字段。
- 对报告涉及的路径、行号、关键符号及本地 SDK 方法签名进行复核；不宣称重新动态验证了每一项问题。
- 当前测试源码有 113 个 `@Test`。既有项目文档记载“113 / 0 失败 / 2 live skipped”，**四轮及本次编制没有重新运行这些测试**。

编制完成检查：十二部分齐全；59条记录均有问题编号、首次轮次、状态、严重程度、代码依据、条件、影响、关联与后续方向；222处文件链接涉及46个文件，路径与引用行号范围均通过检查；另有18个源码文件中的72项关键类名/函数/代码标记通过检查。独立文内复核未发现已知修正缺漏或重要逻辑矛盾。以上是文档与静态证据检查，不是App运行测试。

报告中的源码链接相对于本文件所在的 `project-docs/`；完整 Java/Kotlin 根路径为 `app/src/main/java/com/zouhu/speedlimit/`。链接中的行号只对本基线有效，未来修改后应按符号重新定位。

### 1.2 四轮实际目标与完成工作

| 轮次 | 目标 | 实际完成 | 没有完成的部分 |
|---|---|---|---|
| R1 | 判断架构、状态所有权、资源生命周期与技术债 | 阅读项目文档；核查地图/搜索/导航宿主、导航桥、定位/服务/Provider、TTS 与关键模型；提出三组高价值边界问题 | 未运行 App、未进行 native/GL/内存分析，未确认 NAV-09 根因 |
| R2 | 独立复核 R1，提出最小合理改造边界 | 复核导航失败清理、地图销毁、定位失效含义；检查 SDK AAR 中取消/移除监听接口；明确撤回或限定 R1 的过强判断 | 未验证 SDK 取消接口运行语义、未实施改造、未证明双地图造成白屏 |
| R3 | 检查驾驶员收到的数据是否准确、及时、可信 | 沿定位绑路、限速、摄像头、区间、红绿灯到 HUD 核查字段含义和计算；给出条件性反例与路测场景 | 红绿灯并行专项曾因服务错误未返回，但随后由主审直接补读完成；没有真实道路测试 |
| R4 | 从用户连续操作出发核查跨模块场景 | 核查启动等待窗口、搜索/演示/导航交错、偏航重算、第二次导航、锁屏语音、GPS 通知、权限升级、相机总览和返回键；复核网络恢复行为 | 两项后台探索被主动停止以控制重复扫描，剩余入口由主审直接读取；没有运行级复现 |

四轮均为只读分析；本次唯一新增项目文件为本报告。未修复源码、未改配置、未安装 APK、未修改现有项目文档。

### 1.3 信息来源分层

1. **当前代码事实**：由函数、条件分支、调用顺序、字段映射、默认值及可达路径支持。
2. **技术推断**：在特定输入、时序或平台行为下，代码缺口可能产生的后果。
3. **设计建议**：未来的最小修复方向，不等于已实现，更不等于必须采用某种抽象。
4. **既有用户真机反馈**：来自现有项目文档记录，不是本次审查亲自复现。
5. **未知/未验证**：SDK 内部行为、实际返回数据、系统是否重启进程、道路匹配准确率、native 资源回收等。

### 1.4 既有真机现象：保留，但不替代根因证据

[HANDOFF.md:39–53](HANDOFF.md#L39-L53) 和 [BUG_TRACKER.md:100–118](BUG_TRACKER.md#L100-L118) 记录：

- 导航退出后仍有路线、图钉、配色或比例尺残留。
- 同进程第二次导航严重卡顿，重启 App 恢复。
- 导航默认比例尺仍不符合预期；原生红绿灯和“只显主路线”未达到预期。
- HUD 尺寸和跨城搜索被用户接受；搜索排序有近处结果落后于远处结果的问题。

这些现象本身已有用户反馈依据；**“必然是 native 内存泄漏”“一定是双 MapView”“就是 TTS 泄漏”“只要 sessionId 就能修好”都没有得到证明**。重启恢复只能说明进程重置消除了某种状态，不能唯一定位资源、线程、缓存或 SDK 根因。

### 1.5 适用范围及产品冻结

本报告服务于新主开发模型理解 2.9.2、选择验证工作和在获得授权后进行小步修复。它不适用于已弃用的 2.9.3/2.10.0 实验源码，也不意味着这些实验应恢复。

现有产品记录仍是“冻结修补、只做报告”，见 [DECISIONS_AND_BOUNDARIES.md:130–181](DECISIONS_AND_BOUNDARIES.md#L130-L181)。用户本次只授权编制总报告。第十部分是条件性路线图，不是自动解冻、采购、换 SDK、换宿主或改变视觉的授权。

<a id="part2"></a>
## 第二部分：项目架构与关键数据流

### 2.1 整体结构

```text
MainActivity
  ├─ 地图 SDK 初始化、权限请求、前台服务启动
  └─ CruiseScreen + CruiseViewModel
       ├─ 常驻 MapTransitionLayer → MapLayer → LiveBaiduMap → TextureMapView
       ├─ NaviGuideHost：承载百度 guideView，位于常驻地图下方
       ├─ MapChromeHost：搜索入口、pendingStart、TtsPlayer、导航 HUD
       │    └─ NavSearchScreen：检索、选中目的地、独立预览 MapLayer、路线卡片
       └─ SettingsHost

AppGraph（进程级手工装配）
  ├─ SettingsRepository
  ├─ LocationRepository → MultiSourceLocationSource
  └─ providerFlow → MergedBaiduProvider
                     ├─ BaiduCruiseProvider → HTTP detection/refresh
                     └─ BaiduHorizonProvider → WebSocket + LampDynamicClient

BaiduNavSource（CruiseScreen remember 持有）
  ├─ SDK 初始化/算路/选路/引导
  ├─ active、guideView、sceneRevision、NavUiState
  └─ MapSceneController → 进程共享 BNMapController
```

关键入口：[MainActivity.kt:45–79](../app/src/main/java/com/zouhu/speedlimit/ui/MainActivity.kt#L45-L79)、[CruiseScreen.kt:83–234](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L83-L234)、[AppGraph.kt:23–115](../app/src/main/java/com/zouhu/speedlimit/di/AppGraph.kt#L23-L115)。

整体分层并未失控：`domain`、`provider`、`data` 未发现反向依赖 UI；单模块和手工装配对当前规模并非明显问题。最薄弱的是跨 SDK/Compose 的会话与资源边界，以及跨来源数据的对象/时间一致性，不是目录命名或缺少大型 DI 框架。

### 2.2 定位到巡航信息

1. `CruiseService` 启动前台 location service，然后启动 `LocationRepository`，收集 `latest` 并调用 `AppGraph.provider.updateLocation(sample)`：[CruiseService.kt:36–63](../app/src/main/java/com/zouhu/speedlimit/service/CruiseService.kt#L36-L63)。
2. `MultiSourceLocationSource` 注册 FUSED（API31+）、GPS、NETWORK；按质量等级、精度和时间选源，并使用 1.3 倍精度改善门槛保持当前源，减少跳源：[MultiSourceLocationSource.kt:60–88](../app/src/main/java/com/zouhu/speedlimit/data/location/MultiSourceLocationSource.kt#L60-L88)。
3. `GpsSample` 保留 `hasSpeed/hasBearing/hasAccuracy`、采集时间、单调时钟与 mock 标记；字段缺失与数值为零不应视为同义：[GpsSample.kt:16–42](../app/src/main/java/com/zouhu/speedlimit/domain/model/GpsSample.kt#L16-L42)。
4. `LocationQuality`：地图位置最多 120s；道路数据需 GOOD 且最多 5s；速度需 GOOD、GPS/FUSED、`hasSpeed`、最多 3s 和速度精度条件；NETWORK/mock 不驱动道路数据：[LocationQuality.kt:18–93](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationQuality.kt#L18-L93)。
5. `LocationRepository` 每 500ms 更新 `LocationStatus`，能力短暂下降有 2.5s hold；这意味着原始质量阈值与实际 UI 隐藏时刻不同：[LocationRepository.kt:58–114](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationRepository.kt#L58-L114)。
6. `CruiseViewModel` combine 道路数据、最新定位、定位状态和设置，然后生成 `CruiseUiState`；它没有按道路字段核对来源、匹配位置、采样时间或置信度：[CruiseViewModel.kt:81–160](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L81-L160)。

### 2.3 两条道路来源及合并

**HTTP 巡航：**

`GpsSample` 轨迹（最多25点）→ `BaiduCruiseApi.detection/refresh` → `BaiduResponse.result.routes.firstOrNull()` → `BaiduMappers.toRoadData()` → GPS 每帧重算摄像头距离/推进区间。

移动时通常按 30s 请求节奏；停车时主要依赖本地距离更新。输入 WGS84、请求声明返回 GCJ02，HTTP 摄像头距离计算前 GPS 转 GCJ02：[BaiduCruiseApi.kt:21–47](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduCruiseApi.kt#L21-L47)、[BaiduCruiseProvider.kt:56–166](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L56-L166)。

重要纠偏：当前 DTO/映射器没有证明 HTTP `link_info` 当前道路限速被消费。实际 `RoadData.speedLimit` 来自最近一个非空 `camera.speed_limit`；`roadId` 装的是 `route_id`：[BaiduDtos.kt:19–36](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduDtos.kt#L19-L36)、[BaiduMappers.kt:16–52](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduMappers.kt#L16-L52)。不能沿用文档里的概括，误以为两条来源的限速都天然是当前 link 限速。

**Horizon：**

`sendLoc` → WebSocket position/link/camera/light 事件 → 按 version 管缓存 → 用 position 查 currentLink → `RoadData`。当前 link 优先按 `linkId` 直接取，否则按 path/offset 范围查找；限速仅保留正值且排除现有 `speedLimitType==4` 分支。`probability` 转成 confidence，但 UI 不用它作门控：[BaiduHorizonProvider.kt:258–381](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L258-L381)。

**合并：**

`RoadDataMerger.merge(horizon,http)` 逐字段补缺：限速 Horizon 优先；摄像头整表选源；区间独立取非 NONE；timestamp/confidence 取最大，valid 使用 OR：[MergedBaiduProvider.kt:16–37](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/MergedBaiduProvider.kt#L16-L37)。

这避免了简单拼接两套摄像头造成重复，但不能证明各字段属于同路、同方向、同一时间。HTTP route ID 和 Horizon link ID 不是同一种身份，不能用字符串相等作为通用绑路方案。

### 2.4 限速、摄像头、区间到驾驶展示

- `RoadData.speedLimit` → `CruiseUiState.limit` → 仪表限速牌、摄像头胶囊、区间平均超速判断。
- `cameraAhead/cameraType/distanceToCameraM` → 800m 门控 → “距离后·测速/进入区间/区间结束”。
- `IntervalTracker` 从 rawType 5/9 选起终点；`IntervalEngine` 用速度积分推进；`IntervalSnapshot` 保存阶段、距离、里程、时间和平均速度。
- `CruiseContent` 的区间圆盘又要求当前摘要 `cameraType==INTERVAL`，不只看区间 phase。

代码尾链：[CruiseViewModel.kt:112–146](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L112-L146) → [CruiseScreen.kt:587–667](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L587-L667)。`CameraCapsule` 只格式化传入值，不补做方向、道路或来源判断：[CameraCapsule.kt:87–97](../app/src/main/java/com/zouhu/speedlimit/ui/component/CameraCapsule.kt#L87-L97)。

### 2.5 两条红绿灯链不能混写

**巡航 Lamp：**

最新定位/航向 → `static_lamp_search`（当前点和前向投影点）→ 选 StaticLamp/linkId，缓存3s → `dynamic_lamp_search` → 各方向 phases 和服务端 timestamp → `pollLamp()` 转成 `TrafficLightInfo` → `trafficLightInfo(pos) ?: lampLight` → ViewModel → `TrafficLightCapsule` → `TrafficLightResolver`。

[ LampDynamicClient.kt:88–129](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/LampDynamicClient.kt#L88-L129)、[LampDynamicClient.kt:233–289](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/LampDynamicClient.kt#L233-L289)、[BaiduHorizonProvider.kt:118–153](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L118-L153)。

**Horizon WS 灯：**同 path 优先采用 signed offset；否则可回退坐标直线距离；邻近候选按 onRoute/直行排序；支持服务器到本地的时间偏差校正：[BaiduHorizonProvider.kt:414–461](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L414-L461)、[BaiduHorizonProvider.kt:537–544](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L537-L544)。WS 灯能力是否交付与 Lamp WebAPI 是否可用是不同问题。

**导航灯：**SDK `TrafficLightListener` → 第一组灯的 mainFlow/回退 detail → 只有颜色和 countdown 的 `NavTrafficLight` → NavHud 重新构造 `TrafficLightInfo`。这里没有真实路口 ID、采样时间或距离，不能直接继承巡航链的有效性结论：[BaiduNavSource.kt:740–765](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L740-L765)、[NavHud.kt:534–546](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavHud.kt#L534-L546)。

### 2.6 地图、搜索、导航和语音

- 地图底图由百度 SDK 渲染。首页小地图与展开地图复用同一常驻 View；**搜索预览另建第二个 MapLayer/TextureMapView**，用于隔离路线 fit，不能描述成全 App 始终只有一个地图 View。
- `showSearch/pendingStart` 属于 `MapChromeHost`；`mapExpanded/demo` 属于外层 `CruiseScreen`；导航 active 属于 `BaiduNavSource`；它们不是一个原子状态。
- 搜索附近 POI 与全国建议并行；按 UID 去重、本地/全国策略合并；选中目的地调用 `source.plan()`。已有 seq 防旧结果，但空查询和销毁路径没有覆盖完整。
- `BaiduNavSource.plan()` 把 WGS84 起点转 BD09；POI 终点和路线几何已是 BD09，不应二次转换。
- `startGuide()` 使用 `ADD_MAP=false`，保留 App 地图和自研 HUD；百度 guideView 仍需附着、布局、生命周期。它位于地图下方，并非可以完全省去的视图。
- `MapSceneController` 操作共享原生场景；MapScreen 仍负责 App 相机/Marker/Polyline，导航期停止常规跟随，但保留若干一次性相机操作。
- `NavUiState` 包含 speed/limit、turn、lanes、camera、trafficLight、eta、route、reroute/arrived/fullView 等；它是 HUD 契约，不是完整 SDK 会话状态机。
- MiMo 由 Compose 内 `TtsPlayer` 发起。网络在 IO，播放在 Main；它不由 `CruiseService` 接管。

关键宿主：[CruiseScreen.kt:96–138](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L96-L138)、[CruiseScreen.kt:467–571](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L467-L571)；预览：[NavSearchScreen.kt:395–453](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L395-L453)；导航启动：[BaiduNavSource.kt:351–448](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L351-L448)。

### 2.7 状态与生命周期所有者

| 对象/状态 | 所有者 | 正常存活边界 | 审查关注点 |
|---|---|---|---|
| LocationRepository、SettingsRepository、providerFlow | AppGraph | 进程内共享 | 不把 UI 暂离等同停止整个巡航 |
| 定位订阅/通知 | CruiseService | Service 创建至销毁 | source 订阅与 status 定时更新是两条流 |
| CruiseUiState、beep | CruiseViewModel | ViewModel 生命周期 | navActive 是额外镜像，未纳入 combine |
| BaiduNavSource | CruiseScreen 的 remember | 该组合实例 | stop 不等于彻底 detach 宿主引用 |
| guide manager / View | BaiduNavSource + NaviGuideHost | 一次引导建立/结束 | 创建失败、布局完成、销毁和旧回调边界 |
| 常驻地图/预览地图 | 各自 LiveBaiduMap | 对应 AndroidView/组合节点 | 销毁入口重复；共享 native 实现需验证 |
| showSearch / pendingStart / TTS | MapChromeHost | 展开地图内容存活期间 | 与外层 demo/navActive 未形成互斥关系 |
| BNMapController 场景 | SDK 进程共享 | 不等于单个 Compose View | 旧延迟命令可能作用到新会话 |
| IntervalSnapshot | 当前嵌在 HTTP RoadData 中 | 理应覆盖整段区间 | 却被网络快照替换 |

<a id="part3"></a>
## 第三部分：第一轮审查完整记录——架构与生命周期

### 3.1 目标、范围与初始评价

R1 以项目文档为入口，再沿当前代码核查导航、地图、搜索、定位、道路 Provider、TTS、HUD 和关键测试。结论不是“整个项目应重构”，而是“巡航/领域分层相对合理，共享原生引擎与 UI 局部生命周期的边界薄弱”。

当时优先提出三组方向：导航启动/停止/旧操作隔离；地图所有权；巡航 Provider 失效/取消。这三组是审查方向，不是三个已经证实的生产根因。

### 3.2 导航会话：正常路径有清理，异常路径不闭环

- 初始化用 `initStarted` 防重复，但 `initFailed` 和同步异常不恢复该标记；未就绪的 plan 被放入 `pendingPlan`。失败后新请求可能一直等待而不是进入新初始化（VA-N01）。
- 在 `manager.onCreate()` 之前进入导航场景、应用日夜和显示开关；创建异常/空 View 直接失败返回，没有统一 rollback（VA-N02）。
- stop 先将 manager 字段清空，再在同一个 `runCatching` 顺序调用 pause/stop/destroy；前一步异常会跳过最终销毁（VA-N03）。
- stop 已做主线程转发和同步重入防护，不能说“完全没防护”；但旧600ms verify、只检查 guideActive 的延迟 pin、算路/选路/导航回调缺少完整归属检查（VA-N04/N05/N06）。
- `_state.value = f(_state.value)` 不是原子复合更新。StateFlow 能安全发布值，不意味着多个 SDK 线程的读改写不会丢字段（VA-N06）。
- Activity/owner/observer 引用未在宿主结束时显式 detach，但只有外部长期持有旧 source 才能形成 Activity 泄漏，不能仅凭强引用定性（VA-N07）。

正常停止确实重置 `NavUiState()`、移除 guideView、停止心跳、调用原生场景恢复。因而“所有残留都是因为 HUD 没清”被排除。原生恢复调用存在不代表其返回值、时机、效果已验证。

### 3.3 地图与搜索：发现例外，而不是确认 SDK 禁止双地图

R1 发现主地图常驻，但搜索预览另建地图；同一个 TextureMapView 同时被 DisposableEffect 和 AndroidView.onRelease 销毁（VA-M01/M02）。R1 初步建议优先复用单 View，此建议在 R2 被收紧，见 VA-R01。

同时发现：取消搜索只改变页面可见性，不清 `realNav.route`；主地图在非导航时仍接收该路线（VA-M03）。定位失效时 update 提前返回，后面的 Polyline 删除不执行（VA-M04）。这些是 App 对象层面的残留路径，与百度原生导航路线层不是同一层。

搜索虽然有 seq，但空查询不使旧序号失效、销毁不移除超时 Runnable；共享搜索实例替换 listener 的请求归属还依赖 SDK 行为（VA-S01）。这部分保留为 R1 详细核查成果，未在第一轮精简结论中全部展开。

### 3.4 Provider 与定位：单源定位合理，不代表消费端契约完整

- 定位 start 防重复，awaitClose 注销监听，未发现可直接确认的重复订阅泄漏。
- HTTP 无效样本直接忽略，stop/disconnect 不清旧道路和轨迹，AppGraph 的空样本失效意图没有落地（VA-P01）。
- 阻塞式 OkHttp execute 不随普通 Job.cancel 自动可靠中断；返回后无代际检查（VA-P02）。
- Horizon 回调只看 running，不校验 socket 身份；旧连接事件跨重连的风险需要特定时序（VA-P05）。
- MergedProvider 自建两个长期 collector，disconnect 不终结它们（VA-P04）。R1 曾把这写成“永久泄漏”，报告最终仅保留生命周期缺口及待验证保留风险，见 VA-R06。
- AppGraph 确实先 stop/disconnect 旧 Provider，再替换 providerFlow；不能把问题归因成 flatMapLatest 本身错误。

### 3.5 UI 仲裁、TTS 与维护债

`_navActive` 不在 combine 输入中，setNavActive 本身不触发 CruiseUiState 重算（VA-N09）。不过正常定位 status 携带 ageMs 且每500ms tick，通常会提供后续触发；不能未经测量就写成长期冻结。

TTS 有 IO/Main 分工、替换前释放旧 player、Compose dispose 时 release；但 release 不取消同步 HTTP，也不等于导航 stop 时停止当前音频（VA-N08）。不能写成“每次导航必泄漏一只 MediaPlayer”。

退役网关、设置字段、未使用实验函数增加理解成本；113 个测试中的网关 API/映射/RemoteProvider/迁移约24项属于旧路径，而导航宿主/MapView 生命周期没有对应测试（VA-E01/E02）。这不证明旧测试无价值，也不构成删除它们的自动授权。

### 3.6 R1 未解决的问题

没有 native heap、GPU、线程、SDK 销毁时序或第一/第二次导航对照日志。R1 只能提供残留/卡顿的候选机制，不能宣布 NAV-09 已定位。尤其不应复活已经由 RxJava 缺依赖证据排除的早期启动崩溃假设。

<a id="part4"></a>
## 第四部分：第二轮审查完整记录——复核、修正与最小边界

### 4.1 复核原则

R2 的重点是反证 R1：哪些缺口真实，哪些需要额外前提，修复是否会损坏现有正确行为。以下结论演变必须随交接保留。

| 原始判断或建议 | 复核依据 | 最终判断 |
|---|---|---|
| 双地图破坏单 View，应优先合并预览 | 预览独立 fit 是有意设计，主地图保持相机/过渡连续性 | 双销毁成立；双 View 本身未证实错误。先统一销毁所有者，不贸然合并（VA-R01） |
| 所有不可用 GPS 都应立即清空 | 质量层有最后可信定位、新鲜度和2.5s hold；短时粗定位不同于服务停止 | 保留抗闪断。显式停止、原始定位过期、短暂失真分别处理（VA-R02） |
| 必须完整 sessionId/状态机或串行算路队列 | SDK 已存在取消请求和移除导航监听接口 | 先用现有取消能力及局部归属校验；完整状态机/队列不是前提（VA-R03） |
| 600ms verify 可解释所有二次导航问题 | 只在旧任务与新会话重叠时才会污染新会话 | 窗口真实，普遍根因未成立；数秒后的第二次卡顿不能直接归因它（VA-R04） |
| TTS 不随导航 release 就是持续泄漏 | 有替换释放与组合销毁释放，实例数量未证实增加 | 停止语义/网络取消是风险；“每导航必泄漏”和“卡顿主因”撤回（VA-R05） |
| Merged scope 不取消就必然永久泄漏 | 未证明旧对象到 GC root 的不可回收链；disconnect 还被用作可恢复操作 | 明确生命周期缺口，但堆泄漏需证据；不能直接永久 cancel 后又复用同实例（VA-R06） |
| guideManager 为 null 就可跳过所有 stop 清理 | 创建失败/SDK自行结束可能仍留下全局 dirty scene | manager 句柄、active 标记与共享场景干净不是同一事实（VA-R07） |

最后两项是汇总时对已有问题/方案的证据精度限定，不是新增第五轮缺陷扫描。

### 4.2 SDK 能力证据及边界

R2 在本地缓存 `carnavi 9.0.2` AAR 的 `classes.jar` 中以内存方式读取接口；编制时再次核实：

```text
IBNRoutePlanManager.removeRequestByHandler(android.os.Handler): void
IBNRouteGuideManager.removeNaviListener(IBNaviListener): void
IBNRouteGuideManager.setTrafficLightListener(TrafficLightListener): void
IBNRouteGuideManager.onDestroy(boolean): void
```

证据文件：`C:/Users/<user>/.gradle/caches/modules-2/files-2.1/com.baidu.lbsyun/carnavi/9.0.2/66124ef520e1358d74eb5aa0f9c9ef11d727b520/carnavi-9.0.2.aar`。此路径是环境证据，不是项目运行依赖路径。

**签名确认不等于运行语义确认：**

- removeRequestByHandler 是否只是取消回调，是否同步停止 native 算路，是否还有在途 SUCCESS/TO_NAVI，均未实测。
- setTrafficLightListener 的 Java 参数类型不能证明传 null 清理是受支持契约；没有据此虚构 removeTrafficLightListener。
- onDestroy(false) 的 boolean 含义及对共享引擎的回收程度未在本轮独立验证，不应随意改成 true。
- 缺少明确原生完成信号时，不能用更长 sleep/固定等待冒充销毁完成。

### 4.3 最小改造边界的最终建议

**导航：**尽量限于 BaiduNavSource 及必要调用点。保存当前 plan Handler，取消旧请求并拒收已入队旧回调；补启动失败恢复、确保最终尝试 destroy；保护600ms verify不作用到新 guide。初始化失败后的显式重试不应扩成自动无限重试。SDK 回调状态写入可统一在一个执行上下文，不能仅把 StateFlow 换成另一种容器就当线程安全完成。

**地图：**优先由一个入口负责真正的 View 销毁，另一个入口只清 observer/Runnable/active 状态，并同步清两个 holder。先保留双 View、预览 fit、320ms过渡等待和既有动画。空路线删除不应受定位早退阻断，可独立处理。**320ms 在 R2 被暂时保留不意味着它已成为可靠 native 同步原语；R4 又发现了这一窗口内的操作交错。**

**HTTP Provider：**明确显式 reset/停止、最后可信点过期和短时坏点的区别；持有并取消真实 Call；返回前复核运行归属。恢复后不使用上一行程轨迹。过期策略必须尊重2.5s hold：内部停止匹配与 UI 短暂保持应有明确关系，不能简单把所有错误点立即清屏。静态摄像头缓存与实时道路限速也不能机械套同一个 TTL。

**MergedProvider：**只在实际永久替换时考虑终结内部工作，或让可恢复生命周期能够重建 collector。AppGraph.stopIfUnused 会 disconnect，而后可能再次 connect/start 同一实例；直接永久 cancel scope 会改变正常恢复语义。

### 4.4 实施与验收的两层标准

R2 建议先做易自动验证的 HTTP 边界，再做单一 MapView 销毁，再分批补导航失败路径/取消逻辑。代码不存在硬依赖，但地图先验证有助于排除导航测试干扰。

验收必须分开：

1. 目标不变量是否实现：同一 View 销毁一次；旧响应不能提交；失败仍尝试最终清理。
2. 既有主症状是否消失：第二次卡顿、白屏、退出残留。

第一项通过而第二项仍存在，只能说明改动尚未命中主因，不应继续把补丁堆叠为“已定位修复”。

<a id="part5"></a>
## 第五部分：第三轮审查完整记录——驾驶数据准确性

### 5.1 范围与总判断

R3 不再以类的生命周期为主，而以“一个驾驶员看到的数字究竟代表什么”为主。核查了原始字段、映射、合并、定位关联、计算和最终 HUD 门控。最重要的判断是：**有数据、有新时间戳、有数字可显示，不等于对象与当前道路一致，也不等于覆盖完整行程。**

### 5.2 限速身份混用（VA-D01/D02）

HTTP 的 `nearest` 决定摄像头类型/距离，`speedCam` 决定限速，二者可能不同；随后 GPS 重算最近摄像头但不重算 `RoadData.speedLimit`。Horizon 的 currentLink 限速和 HTTP 的点位限速又被当作同义值合并。

示例是条件性输入反例，不是路测：当前道路80、摄像头60，Horizon存在80时胶囊可显示80；Horizon缺值时又可把前方摄像头60提前当当前道路限速。区间平均判断也共用该值。应先明确字段适用对象，不应凭默认优先级选“更小/更大限速”代替语义。

### 5.3 摄像头前后关系与合并漏报（VA-C01/D03）

HTTP 初次及本地每帧都使用无符号 Haversine 距离。即使服务端初始列表只含前方点，车辆驶过后它仍留在缓存，距离会回升但 `cameraAhead` 仍为 true；它还可能比真正前方点更近。弯路的直线距离也不是沿路距离。

Horizon 并非完全没有保护：同 path 使用 signed offset，已经在后方超过5m的点会被过滤。但不同 path 的坐标回退不能提供同等保证。

合并器只要 Horizon 存在任何摄像头就整表优先；若它只有非测速点而 HTTP 有有效测速点，Horizon的 `cameraAhead=false` 会压掉 HTTP 提醒。这一反例可以用模型输入复现，不必先上路。

### 5.4 区间测速的五层缺口（VA-I01～I05）

1. **网络刷新层**：新 RoadData 默认 interval=NONE，成功响应整体覆盖累计状态；超过一次刷新周期的区间可能归零/重入。
2. **配对与几何层**：起终点各自取最近，没有配对身份；跨 link 回退使用距离之和。车辆距起点500m、距终点1500m且两者在同一直线前方，实际区间1000m，却可得到2000m。
3. **观测层**：位置可用不保证速度可用；hasSpeed=false时速度字段为0，但区间仍积分。间隔超过5s的部分被截掉，不能再声称覆盖整段时间/里程；APPROACH主要靠积分而非最新起点距离校正，驶离原道路也无相应身份判断。
4. **阶段展示层**：最近点是INTERVAL而phase=NONE时仍显示“进入区间”，读取默认0m；终点附近/冷却期可出现“0m后进入区间”。
5. **摘要耦合层**：平均圆盘要求最近摄像头为INTERVAL，区间内普通测速点更近会隐藏仍在累计的区间；合并器还可用Horizon摄像头搭配HTTP区间。

数值非负和同link offset差是正确保护，但不足以证明整段平均值正确。平均速度应被视为待验证的估计，不能以“圆盘已显示”作为功能验收。

### 5.5 红绿灯身份与时间（VA-L01～L03）

Lamp static 选中 link 缓存3s；缓存期间只改直线距离，不重新判定是否已过路口。chooseAhead 在全部候选不在前方时回退到全部候选；Provider转换时丢掉 Result.linkId。转弯、低速经过、密集相邻路口需实测，不能据源码断言百度必然返回错误候选。

巡航相位推进已使用period并在耗尽后返回null，UNKNOWN/OFF隐藏、黄闪分支正确。不能沿用早期“所有黄闪都不亮”“相位无限循环”等旧记忆。缺timestamp回退now、手机时钟偏差、各方向是否同一时间锚点仍存在证据缺口。

导航灯模型无采样时间/距离；HUD每次执行用now和固定100m重建相位，可能在其他导航字段触发重组时反复锚定。100m只用于门控，不是界面真实展示了100m。真实导航灯尚无本轮交付证据，不能把冻结/回跳写成路测结论。

### 5.6 定位与道路关联（VA-G01～G03、VA-M04）

GOOD只是本地门槛：精度阈值100m、缺精度非NETWORK默认30m，并不证明主辅路/立体路层正确。未知bearing保留hasBearing=false，但上传仍发数值0；Horizon低概率匹配未被展示门控使用。

Horizon最多继续发送60s内最后可信点，sendLoc将点的ts改成now，返回position再刷新positionAt。这样“刚收到回包”不一定对应“刚采集定位”。UI自身仍会过期隐藏，因此**不能说失星后必然持续显示60秒道路数据**；风险在短时保持和恢复时新GPS与旧匹配先后到达。

地图位置最多120s是原有容忍策略；但既有Marker在hasPosition=false时未移除，实际可继续留在已显示地图上。这是显示对象失效缺口，不只是阈值大小问题。

### 5.7 R3 的验证与优先级结论

当时优先建议：限速对象/来源一致性、区间整段正确性、摄像头前后关系及合并漏报。红绿灯实际错误可能有很高驾驶后果，但不能因后果严重就把未交付/未路测路径写成已发生故障。

路测必须记录原始GPS、path/link/probability、摄像头原始类型/坐标/限速、lamp link/timestamp/phases与最终HUD。录屏只能看到结果，不能定位错误发生在源、映射、合并还是展示。

<a id="part6"></a>
## 第六部分：第四轮审查完整记录——端到端操作场景

### 6.1 范围及与前三轮的区别

R4 聚焦一个操作被多个状态片段分别解释的结果，不再次展开旧回调、双销毁和HTTP缓存本身。新增证据主要来自 CruiseScreen / MapChromeHost / BaiduNavSource / MapScreen / MainActivity / CruiseService 的组合。

### 6.2 启动等待期间的两条交错（VA-F01/F02）

**A→B未经再次点击开始：**A算路成功→点击开始→pendingStart=true、搜索关闭→320ms内重新打开搜索→原启动协程取消但pendingStart仍true→选择B并等待成功→点击搜索页内返回→pendingStart触发startGuide，使用当前B路线。

必须保留两个前提：重新打开搜索发生在320ms内；最后用的是页面内返回而非系统返回。正常系统返回收起地图会令live=false、取消等待并清pendingStart，是已有保护，不能混写。

**演示与真实导航同时有效：**同一等待窗口点击演示，开始流程之后不再重置demo。显示优先navActive，HUD退出却优先demo；第一次HUD退出可能只关演示不关真实guide。系统返回优先停止真实导航，剩余demo又可接管显示。这是不需SDK旧回调也能形成的状态交错。

### 6.3 后台语音与通知不是同一存活边界（VA-F03/F06）

真实导航状态经 collectAsStateWithLifecycle 进入 Compose；界面低于STARTED后不再收集新状态，而MiMo唯一调用点依赖该状态的LaunchedEffect。即使SDK在后台仍计算引导，新的turn也到不了这条MiMo链；已播放的一句可能继续，不代表新指令仍工作。不能据此断言SDK不存在另一条语音，只能确认App自有链缺口。

另一个独立场景：GPS停止产生新sample时，LocationRepository.status仍定时过期，ViewModel能隐藏速度，但Service只收集latest来更新通知。锁屏/通知上的“当前速度”可保留旧值。这与后台语音是两项不同缺陷，不应合并成“前台服务失效”。

### 6.4 SDK操作成功与App状态未同步（VA-F04/F05/F08）

- 偏航成功回调只清reroute，不更新App路线几何；若SDK不再次通知原plan Handler，HUD已恢复引导但App折线仍旧。真实视觉取决于SDK回调与原生绘制，列风险而非必现。
- 退出重置NavUiState，不重置lastSpeed/lastLimit；第二次首批数据与上次相同且没有中间哨兵时，去重吞掉有效更新，新HUD保持0/null。
- guide已启动后、1.2s相机任务前点击总览，用户指令设置fullView=true，但延迟任务仍写车辆位置与固定zoom，可能出现地图回驾驶视角而按钮仍为“取消总览”。需要真机确认写入是否生效。

### 6.5 权限、返回与恢复（VA-F07/F09/F10/F11）

- 粗定位启动后，在**原进程与订阅仍存活**的情况下授予精确定位，原订阅不会补注册GPS/FUSED。系统若杀进程则冷启动重新订阅，不能把两条路径混写。
- 搜索页内返回只关闭搜索；键盘已隐藏时系统返回由根BackHandler收起地图，因为它不知道showSearch。
- 启动中切后台，startWhenLaidOut只校验view附着/尺寸，不检查宿主RESUMED；可能在暂停后调用manager.onResume，也可能因view未附着而超时，不能预设唯一结果。
- Horizon有失败清空和退避重连；搜索只由query/city/定位能力变化触发；TTS失败前已记lastText。网络恢复不是全模块共同的“已恢复事件”。过期语音不补播本身可能合理，但失败与成功播报被同一去重字段混淆。

### 6.6 R4 尚需实机确认的部分

320ms交错用UI自动操作更易稳定复现；锁屏语音需区分SDK独立播报；权限需记录PID；偏航需记录route hash和回调序列；总览需记录App/SDK相机写入顺序。没有据此新增一个“已经证实的白屏/二次卡顿根因”。

<a id="part7"></a>
## 第七部分：跨轮次问题关联

### 7.1 有直接因果或数据关联的组

| 关联组 | 问题编号 | 关联含义 |
|---|---|---|
| 导航失败与共享场景 | VA-N02/N03/N04、VA-M01/M02、VA-O01/O02 | 均是退出残留/二次卡顿的候选机制；尚不能合成一个已证实根因 |
| 用户启动意图与会话 | VA-F01/F02、VA-N05 | 即使取消所有旧SDK回调，pendingStart/demo的本地交错仍存在 |
| 真实导航数据与自绘地图 | VA-F04/F08、VA-M03/M04 | SDK引导正确不保证App折线、相机和HUD模式一致；取消预览残留与偏航不同步是不同触发链 |
| 定位质量与数据复活 | VA-P01/P02、VA-G01/G02/G03、VA-F06/F07 | 定位恢复、匹配恢复、通知刷新、权限重新订阅不是一个事件 |
| 限速与执法对象 | VA-D01/D02/D03、VA-C01、VA-I02/I05 | 摄像头列表选源、当前路限速、点位限速和区间不能独立拼成虚假的统一对象 |
| 区间累计 | VA-I01/I02/I03/I04/I05、VA-P03 | 正常刷新覆盖、配对错误、观测缺失、展示门控、并发回写分别影响不同环节 |
| 语音生命周期 | VA-N08、VA-F03/F11 | 请求取消、后台新指令触发、失败去重分别需要验证，释放player不能一次解决全部 |
| 灯态身份/时间 | VA-L01/L02/L03、VA-G02/G03 | 正确phase算法不能弥补错误路口、假时间锚点或未知航向 |

### 7.2 可能的共同原因，但不是通用修复方案

导航、地图、Provider确实共同暴露“异步工作寿命超过逻辑所有者，终止与提交边界不清”的问题。数据链还暴露“对象身份与采样时间在映射中丢失”的问题。

但不应因此引入包办一切的SessionManager：网络Call、MapView、SDK guide、定位订阅、区间统计有不同生命周期和重启语义。应在实际边界明确所有者、有效输入和终态，不设计假想通用框架。

### 7.3 表面相似、必须分开的事项

- 用户报告的第二次导航卡顿、第二次速度更新被去重吞掉、旧verify清新场景，是三个不同问题。
- 原生导航路线层残留、App Polyline未删、Marker仍显示、旧路线在偏航后未更新，不能都叫“地图没清干净”。
- GPS位置质量、SDK道路匹配概率、摄像头适用道路、灯所属路口不是同一种confidence。
- 当前路限速、点位限速、区间执法限速不能仅因单位相同就合并。
- 缺少自动重试不一定错误：过期语音应否补播、静止摄像头多久更新，需要产品与数据语义，不是统一开关。
- 巡航车信未采购不是解析bug；导航drawable车道可用不证明巡航能力可用。

### 7.4 修复可能同时影响的功能

地图释放调整会影响预览退出、地图动画、首帧和原生引擎；Provider reset会影响轨迹匹配、静止状态与区间；变更限速字段会影响所有限速牌和超速颜色；把语音移出UI会改变后台行为和资源寿命；添加算路取消会影响多路线与SUCCESS/TO_NAVI时序。任何一个都需要围绕具体不变量回归，不能只看编译通过。

<a id="part8"></a>
## 第八部分：完整问题清单

### 8.1 状态与严重程度口径

每个编号是本报告内的唯一ID，**不与旧 BUG_TRACKER 的 NAV-xx 编号混用**。R1/R2/R3/R4表示首次核查轮次；“背景”表示项目已有用户反馈，不是本轮新发现。

- **A 代码已确认**：当前实现直接支持缺口、确定条件下错误分支或算法反例；不表示每次使用都会出现。
- **B 高可信风险**：路径与缺失防护已确认，但具体运行后果依赖时序/输入/外部持有关系。
- **C 待运行验证**：必须运行App、检查SDK/Android行为或采集资源证据才能判断关键结果。
- **D 待道路验证**：需要真实道路/原始业务数据回放确认对象关联及实际正确性。
- **E 已修正或已撤回**：不再作为原先表述下的有效问题；保留演变与替代判断。

状态分类不是线性成熟度：A项仍可能需要D验证影响范围；D项代码也可以已核对。每条的“缺口/验证”说明尚缺哪一层证据。

清单统计：**59条记录＝A类27条＋B类17条＋C类6条＋D类2条＋E类7条**。这不是“59个已确认Bug”：其中包含待验证风险、既有用户反馈现象和已修正/撤回判断。

严重程度按本次任务统一为：P0驾驶数据正确性或严重错误操作；P1重要可靠性/生命周期；P2一般边界；P3维护性。它与R4报告当时的P1/P2标签不直接等值。**P0也不代表已获修复授权；风险项的P0首先表示优先取证。**

### 8.2 导航会话与仲裁

<a id="VA-N01"></a>
#### VA-N01 初始化失败后的请求可能永久等待
- **模块/首次/等级/状态：**BaiduNavSource；R1，R2复核；P1；A 代码已确认。
- **代码：**[BaiduNavSource.kt:174–218](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L174-L218)、[BaiduNavSource.kt:268–285](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L268-L285)。
- **条件：**第一次initFailed或同步init异常，之后在同一个source上再次算路。
- **证据及推理：**initStarted保持true，naviInited为false；新plan只更新pendingPlan，没有新init消费它。失败还可能丢弃原pendingPlan而不完成其onResult。
- **驾驶影响：**重试界面动作不产生新算路，看似持续等待；不代表每次离线都必触发此分支。
- **缺口/关联/方向：**SDK失败后的合法重试方式需运行确认；关联VA-N02、VA-R03。显式重试应有终态，不做自动无限重试。

<a id="VA-N02"></a>
#### VA-N02 guide创建失败缺少场景回滚
- **模块/首次/等级/状态：**BaiduNavSource、MapSceneController、MapChromeHost；R1/R2；P1；A 代码已确认。
- **代码：**[BaiduNavSource.kt:387–413](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L387-L413)、[CruiseScreen.kt:484–497](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L484-L497)。
- **条件：**已改变共享场景后，manager.onCreate抛异常或返回null。
- **证据及推理：**导航显示/日夜/场景先开启，失败直接return false；UI仅重新打开搜索，不能替代原生场景恢复。
- **驾驶影响：**下一次操作可能在半导航场景上继续，地图样式/图层异常；不能凭此断言发生了native泄漏。
- **缺口/关联/方向：**关联VA-N03、VA-O01/O02。需要onCreate失败注入，核实部分初始化manager允许怎样终结；补统一失败回滚，不盲调完整生命周期。

<a id="VA-N03"></a>
#### VA-N03 停止链前序异常会跳过最终destroy
- **模块/首次/等级/状态：**BaiduNavSource；R1/R2；P1；A 代码已确认。
- **代码：**[BaiduNavSource.kt:580–603](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L580-L603)。
- **条件：**onPause或onStop抛异常。
- **证据及推理：**三个调用共处一个runCatching；manager字段提前置null，异常后未执行的destroy没有可重试的所有者句柄。
- **驾驶影响：**UI可能认为已退出而SDK未完整终结；第二次资源竞争是风险，不是已定位结论。
- **缺口/关联/方向：**关联VA-N02/N04、VA-O02。分别保护前序操作并保证最终尝试destroy；是否能重复destroy或重试必须遵循SDK，不保留任意无限重试。

<a id="VA-N04"></a>
#### VA-N04 旧延迟命令可作用于新导航场景
- **模块/首次/等级/状态：**BaiduNavSource、MapSceneController；R1，R2限定；P1；B 高可信风险。
- **代码：**[BaiduNavSource.kt:94–107](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L94-L107)、[BaiduNavSource.kt:521–524](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L521-L524)、[BaiduNavSource.kt:564–618](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L564-L618)。
- **条件：**旧stop的600ms verify与新guide重叠，或旧pin任务执行时已有另一个guide；重复stop越过同步stopping保护。
- **证据及推理：**verify无归属检查；其他pin只看guideActive；控制器是共享对象。stopping仅防同步重入，不防先后重复调用。
- **驾驶影响：**新导航可能被恢复成巡航场景或收到旧相机设置。
- **缺口/关联/方向：**关联VA-F08、VA-R04/R07。取消已知Runnable并检查当前拥有者；不能说正常数秒后的第二次卡顿必由600ms任务引起。

<a id="VA-N05"></a>
#### VA-N05 算路和选路完成结果缺少请求归属
- **模块/首次/等级/状态：**BaiduNavSource、NavSearchScreen；R1/R2；P1；B 高可信风险。
- **代码：**[BaiduNavSource.kt:221–285](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L221-L285)、[BaiduNavSource.kt:291–318](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L291-L318)、[NavSearchScreen.kt:298–313](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L298-L313)。
- **条件：**A后发起B、快速选路线、关闭预览/stop后旧消息或延迟capture到达。
- **证据及推理：**匿名Handler不保存取消，SUCCESS/TO_NAVI/700ms补抓可直接写routeReady/route；select回调也不核对最后选择。captureRoute读取SDK全局当前结果，不是请求自带几何。
- **驾驶影响：**预览、选中标签和启动路线可能不同步。
- **缺口/关联/方向：**关联VA-S01、VA-F01/F04。SDK有removeRequestByHandler，但运行语义未证实；先显式取消与局部归属检查，必要时才单在途排队。

<a id="VA-N06"></a>
#### VA-N06 guide回调的状态复合更新与线程边界不完整
- **模块/首次/等级/状态：**BaiduNavSource；R1；P1；B 高可信风险。
- **代码：**[BaiduNavSource.kt:621–688](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L621-L688)、[BaiduNavSource.kt:731–765](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L731-L765)。
- **条件：**多个SDK回调并发，或旧guide在stop/new guide边界仍回调。
- **证据及推理：**update是读旧state再写copy；guarded只捕获异常，不做序列化/会话校验；日夜回调可直接调用场景控制器。
- **驾驶影响：**字段更新丢失、旧车道/灯态或道路信息污染新状态；实际回调线程分布未测。
- **缺口/关联/方向：**关联VA-N04/N05、VA-F05。记录线程与guide身份后选择单执行上下文或原子更新；只换StateFlow不解决复合操作。

<a id="VA-N07"></a>
#### VA-N07 宿主销毁后缺少显式detach边界
- **模块/首次/等级/状态：**BaiduNavSource；R1；P2；B 高可信风险。
- **代码：**[BaiduNavSource.kt:115–171](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L115-L171)、[BaiduNavSource.kt:564–618](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L564-L618)。
- **条件：**Activity销毁后，SDK listener/pending plan/延迟任务继续持有旧source。
- **证据及推理：**ON_DESTROY只stop；activity/owner/observer/pendingPlan没有统一detach清理。
- **驾驶影响：**可能跨宿主保留旧Activity；正常同Activity内持有这些字段并非泄漏。
- **缺口/关联/方向：**关联VA-N05/N06。需heap引用链；补宿主detach而不是以WeakReference替代生命周期。不将GC可回收引用环直接称为泄漏。

<a id="VA-N08"></a>
#### VA-N08 TTS停止语义与网络取消未绑定导航结束
- **模块/首次/等级/状态：**TtsPlayer、MapChromeHost；R1/R2；P2；B 高可信风险。
- **代码：**[TtsPlayer.kt:32–51](../app/src/main/java/com/zouhu/speedlimit/data/tts/TtsPlayer.kt#L32-L51)、[TtsPlayer.kt:74–95](../app/src/main/java/com/zouhu/speedlimit/data/tts/TtsPlayer.kt#L74-L95)、[CruiseScreen.kt:525–541](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L525-L541)。
- **条件：**距离频繁改变取消旧effect、网络慢、退出导航但MapChromeHost继续存在。
- **证据及推理：**阻塞execute没有Call取消；release仅释放player；导航stop不直接停止player。协程取消不意味着底层同步网络马上结束。
- **驾驶影响：**旧播报可能继续、请求占用至返回或超时；没有证明每次导航增加一只永久player。withContext的取消也使“旧响应一定在dispose后播放”不能成立。
- **缺口/关联/方向：**关联VA-F03/F11、VA-R05。分别测试取消Call、终止播放与最新指令；不要将此直接定为NAV-09根因。

<a id="VA-N09"></a>
#### VA-N09 导航仲裁状态未作为combine输入
- **模块/首次/等级/状态：**CruiseViewModel、CruiseScreen；R1；P2；A 代码已确认。
- **代码：**[CruiseViewModel.kt:76–100](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L76-L100)、[CruiseScreen.kt:128](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L128)。
- **条件：**navActive改变，但道路/定位/status/设置尚未产生新值。
- **证据及推理：**setNavActive仅写独立Flow；build读取其瞬时值；提示音又在collect时读取一次，非同一快照。
- **驾驶影响：**巡航抑制/恢复滞后，提示音仲裁与UI可能短暂不一致。
- **缺口/关联/方向：**关联VA-F03。通常status的500ms年龄tick会触发重算，不宜写成普遍无限滞后；将实际仲裁输入纳入同次派生并测试静止/无新定位。

### 8.3 地图与搜索

<a id="VA-M01"></a>
#### VA-M01 同一TextureMapView有两个销毁所有者
- **模块/首次/等级/状态：**LiveBaiduMap；R1/R2；P1；A 代码已确认。
- **代码：**[MapScreen.kt:459–479](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L459-L479)、[MapScreen.kt:710–724](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L710-L724)、[MapScreen.kt:820–831](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L820-L831)。
- **条件：**预览或地图组合节点被移除，onDispose与onRelease均执行。
- **证据及推理：**mapHolder和createdView指向同一View，两处分别pause/destroy，无共享once标记或同步清空。
- **驾驶影响：**可能触发重复native teardown；是否造成白屏/崩溃取决于SDK容忍度。
- **缺口/关联/方向：**关联VA-M02、VA-O01/O02。先统一销毁所有者并统计每个View的create/destroy，不先合并两张地图。

<a id="VA-M02"></a>
#### VA-M02 双地图预览与共享native引擎的实际兼容性
- **模块/首次/等级/状态：**CruiseScreen、NavSearchScreen、MapScreen；R1，R2下修；P2；C 待运行验证。
- **代码：**[CruiseScreen.kt:167–183](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L167-L183)、[NavSearchScreen.kt:395–409](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L395-L409)、[CruiseScreen.kt:490–495](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L490-L495)。
- **条件：**常驻地图存在时打开路线预览，然后退出预览进入guide。
- **证据及推理：**两个MapLayer各建View，320ms只等待时间、不证明native完成；但独立fit是有意职责隔离。
- **驾驶影响：**共享引擎干扰是候选风险；没有证据证明双View必然错误。
- **缺口/关联/方向：**关联VA-M01、VA-R01。先修双销毁并观察，保留已认可相机和过渡；不自动安排单地图重构。

<a id="VA-M03"></a>
#### VA-M03 退出搜索预览不等于取消预览路线
- **模块/首次/等级/状态：**CruiseScreen、NavSearchScreen、BaiduNavSource；R1详细核查，R4补充返回语义；P2；A 代码已确认。
- **代码：**[CruiseScreen.kt:107–114](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L107-L114)、[CruiseScreen.kt:560–569](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L560-L569)、[NavSearchScreen.kt:357–360](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L357-L360)。
- **条件：**已算路后点击页面返回，或修改查询令selected=null。
- **证据及推理：**只改页面/选择状态，不清source.route；外层非导航时仍传realNav.route给常驻地图。
- **驾驶影响：**放弃预览后仍可看到路线，容易与活动导航混淆；产品若明确要求保留预览则需要另行定义其含义。
- **缺口/关联/方向：**关联VA-N05、VA-F09。区分预览取消与导航停止，不用重建MapView清路线。

<a id="VA-M04"></a>
#### VA-M04 定位失效阻断Polyline删除并保留旧位置Marker
- **模块/首次/等级/状态：**LiveBaiduMap；R1发现路线分支、R3补充位置点；P2；A 代码已确认。
- **代码：**[MapScreen.kt:898–945](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L898-L945)、[MapScreen.kt:194–229](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L194-L229)。
- **条件：**地图已显示且有overlay，之后hasPosition=false；同时路线可能清空。
- **证据及推理：**定位早退在overlay reconciliation之前；Marker没有失效删除分支，已揭示地图也不因此重新隐藏。
- **驾驶影响：**旧位置看起来仍是当前点，旧路线也可能继续留在地图上；不等于Provider还在提供有效道路数据。
- **缺口/关联/方向：**关联VA-F06、VA-G03。测试关闭GPS超过地图有效期；对象撤下与正常跟随分别处理。

<a id="VA-S01"></a>
#### VA-S01 搜索序号和销毁没有覆盖全部异步出口
- **模块/首次/等级/状态：**NavSearchScreen；R1详细核查；P2；B 高可信风险。
- **代码：**[NavSearchScreen.kt:104–110](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L104-L110)、[NavSearchScreen.kt:213–295](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L213-L295)、[NavSearchScreen.kt:334–343](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L334-L343)。
- **条件：**搜索在途时清空查询/退出页面；或连续查询复用同一SDK搜索实例。
- **证据及推理：**空查询不递增seq；dispose销毁搜索对象但不移除2.5s Handler任务；finish仍可进入city兜底。SDK是否将旧响应派给新listener未核实。
- **驾驶影响：**清空后结果回填、页面退出后访问已销毁对象、选到与查询不一致的地点。
- **缺口/关联/方向：**关联VA-N05、VA-F01/F09。失效所有出口、取消已知Runnable；请求归属需SDK运行测试，不仅加UI序号。

### 8.4 Provider生命周期与并发

<a id="VA-P01"></a>
#### VA-P01 HTTP旧道路与轨迹缺少完整失效语义
- **模块/首次/等级/状态：**BaiduCruiseProvider、AppGraph；R1/R2；P0；A 代码已确认。
- **代码：**[BaiduCruiseProvider.kt:64–110](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L64-L110)、[AppGraph.kt:82–86](../app/src/main/java/com/zouhu/speedlimit/di/AppGraph.kt#L82-L86)。
- **条件：**GPS长时间不可用、请求失败、服务停止后再恢复。
- **证据及推理：**不可用样本直接return，stop不清road/latest/track，异常只改状态；AppGraph发出的全空GpsSample也被忽略。
- **驾驶影响：**恢复时旧限速/摄像头先重现，首次detection可能夹带上段轨迹。UI失效隐藏不等于底层清理。
- **缺口/关联/方向：**关联VA-D01/D02、VA-G03、VA-R02。区分短坏点、最后可信点过期、显式reset；保持抗闪断，不对每个坏点立即清屏。

<a id="VA-P02"></a>
#### VA-P02 取消HTTP协程不阻止在途同步请求回写
- **模块/首次/等级/状态：**BaiduCruiseApi、BaiduCruiseProvider；R1/R2；P1；A 代码已确认。
- **代码：**[BaiduCruiseApi.kt:43–47](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduCruiseApi.kt#L43-L47)、[BaiduCruiseProvider.kt:77–99](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L77-L99)。
- **条件：**stop/restart发生于execute阻塞期间，旧请求之后成功返回。
- **证据及推理：**只cancel Job，未持有Call取消；返回后到写road/status之间无挂起点、运行状态或代际检查。
- **驾驶影响：**旧响应覆盖新行程或将停止状态重新置ONLINE；是否遇到取决于响应时序。
- **缺口/关联/方向：**关联VA-P01/P03。用可控阻塞请求验证取消和拒绝迟到结果，两者都需要，不以cancel Job代替网络取消。

<a id="VA-P03"></a>
#### VA-P03 HTTP响应与GPS重算的读改写可能互相覆盖
- **模块/首次/等级/状态：**BaiduCruiseProvider；R3详细核查；P1；B 高可信风险。
- **代码：**[BaiduCruiseProvider.kt:79–84](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L79-L84)、[BaiduCruiseProvider.kt:120–166](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L120-L166)。
- **条件：**GPS读取current后、写updated前，IO响应写入新RoadData。
- **证据及推理：**旧current.copy可以覆盖刚到的相机列表/区间；trackLock不保护整份road；StateFlow值线程安全不保证复合更新原子性。
- **驾驶影响：**新列表退回旧列表，距离/区间状态跳变。
- **缺口/关联/方向：**关联VA-I01、VA-P02。用受控交错测试或单一更新上下文证明，不以实际频率未知为由宣布已复现。

<a id="VA-P04"></a>
#### VA-P04 MergedProvider内部collector没有明确终结边界
- **模块/首次/等级/状态：**MergedBaiduProvider、AppGraph；R1/R2；P3；B 高可信风险。
- **代码：**[MergedBaiduProvider.kt:47–78](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/MergedBaiduProvider.kt#L47-L78)、[AppGraph.kt:52–96](../app/src/main/java/com/zouhu/speedlimit/di/AppGraph.kt#L52-L96)。
- **条件：**实际切换AK/永久替换Provider，或暂时disconnect后重用。
- **证据及推理：**两个无限collect使用内部scope，disconnect只断子源。缺少可区分暂停与终结的所有权；但不等于证明对象永久不可GC。
- **驾驶影响：**潜在保留/资源管理困难；当前设置无AK输入，频繁切换并非正常驾驶高频路径。
- **缺口/关联/方向：**关联VA-R06、VA-E03。heap验证保留链；不要在可重连disconnect永久cancel而不重建collector，破坏恢复。

<a id="VA-P05"></a>
#### VA-P05 Horizon连接回调未核对socket代际
- **模块/首次/等级/状态：**BaiduHorizonProvider、BaiduHorizonClient；R1；P1；B 高可信风险。
- **代码：**[BaiduHorizonProvider.kt:191–254](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L191-L254)、[BaiduHorizonClient.kt:82–113](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduHorizonClient.kt#L82-L113)。
- **条件：**旧连接的在途认证/事件跨越重启或重连，running再次true。
- **证据及推理：**provider回调不检查socket身份。客户端onClosed/onFailure已有closed保护，不能说完全没防护；onMessage/认证仍存在跨代际候选路径。
- **驾驶影响：**新快照被旧事件清空/替换、连接状态抖动或丢掉当前socket引用。
- **缺口/关联/方向：**关联VA-G03、VA-F11。记录连接身份和认证事件顺序；现有退避重连应保留，不能把正常重连一律判bug。

### 8.5 数据对象与摄像头语义

<a id="VA-D01"></a>
#### VA-D01 当前路限速、点位限速和区间限速共用字段
- **模块/首次/等级/状态：**BaiduMappers、RoadDataMerger、CruiseViewModel、CruiseContent；R3；P0；A 代码已确认。
- **代码：**[BaiduMappers.kt:34–49](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduMappers.kt#L34-L49)、[CruiseViewModel.kt:114–145](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L114-L145)、[CruiseScreen.kt:643–649](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L643-L649)。
- **条件：**Horizon当前路限速与点位限速不同；或HTTP最近有距离点与最近有非空限速点不同；或GPS重算最近点变化。
- **证据及推理：**speedCam与nearest分选；speedLimit在GPS重算时不更新；最终所有限速牌及区间平均判定共用limit。
- **驾驶影响：**提前显示前方路段限速、胶囊限速属于另一点、区间按非本区间阈值判断。
- **缺口/关联/方向：**关联VA-D02、VA-C01、VA-I05。先定义适用对象与缺失语义，以冲突fixture证明；真实字段覆盖需要道路原始响应。

<a id="VA-D02"></a>
#### VA-D02 跨源拼装没有对象和字段新鲜度一致性
- **模块/首次/等级/状态：**RoadDataMerger、RoadData、CruiseViewModel；R1发现相机/区间，R3深化；P0；A 代码已确认。
- **代码：**[MergedBaiduProvider.kt:17–36](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/MergedBaiduProvider.kt#L17-L36)、[BaiduMappers.kt:41–51](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduMappers.kt#L41-L51)、[BaiduHorizonProvider.kt:366–380](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L366-L380)。
- **条件：**两个来源绑路/刷新时刻不同，或Horizon有摄像头而区间只有HTTP。
- **证据及推理：**字段分别补缺，timestamp/confidence取max，valid OR；route_id与linkId混装roadId；UI不复核来源。
- **驾驶影响：**现实中不存在的组合状态：新道路身份＋旧点位限速＋另一源摄像头＋HTTP区间；新总时间戳掩盖旧字段。
- **缺口/关联/方向：**关联VA-D01/D03、VA-I01/I05、VA-G01。用源冲突回放验证；不要只加全局TTL或比较异义roadId便声称一致性完成。

<a id="VA-D03"></a>
#### VA-D03 Horizon非测速摄像头可遮掉HTTP测速提醒
- **模块/首次/等级/状态：**BaiduHorizonProvider、RoadDataMerger；R3；P0；A 代码已确认。
- **代码：**[BaiduHorizonProvider.kt:361–376](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L361-L376)、[MergedBaiduProvider.kt:18–31](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/MergedBaiduProvider.kt#L18-L31)。
- **条件：**Horizon列表非空但只有OTHER，HTTP存在800m内测速点。
- **证据及推理：**合并选源只看列表非空，而Horizon cameraAhead只对测速类成立；结果整套HTTP摘要被覆盖为false。
- **驾驶影响：**核心测速提醒漏报。
- **缺口/关联/方向：**关联VA-D02、VA-C01。条件输入可用纯模型测试确定；真实返回组合频率需路测，不预设两表直接拼接就是正确修复。

<a id="VA-C01"></a>
#### VA-C01 HTTP附近摄像头被解释成前方摄像头
- **模块/首次/等级/状态：**BaiduMappers、BaiduCruiseProvider、CameraCapsule；R3；P0；A 代码已确认。
- **代码：**[BaiduMappers.kt:19–35](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduMappers.kt#L19-L35)、[BaiduCruiseProvider.kt:130–164](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L130-L164)、[CameraCapsule.kt:91–97](../app/src/main/java/com/zouhu/speedlimit/ui/component/CameraCapsule.kt#L91-L97)。
- **条件：**驶过缓存点、弯道、平行道路、方向变化，尚无下一次响应替换列表。
- **证据及推理：**无符号直线距离选最近，有测速点即cameraAhead；没有通过淘汰或按当前路进度判断。即使初始服务端过滤正确，驶过后也破坏前方前提。
- **驾驶影响：**后方点仍写“后”，遮住下一摄像头、距离回升/跳变；不等于提示音每帧重复。
- **缺口/关联/方向：**关联VA-D01/D03、VA-I02。保留Horizon同path signed-offset保护；以经过点前后轨迹和原始列表验证方向/沿路距离。

### 8.6 区间测速

<a id="VA-I01"></a>
#### VA-I01 正常HTTP刷新覆盖整段区间累计
- **模块/首次/等级/状态：**BaiduMappers、BaiduCruiseProvider、IntervalSnapshot；R3；P0；A 代码已确认。
- **代码：**[BaiduMappers.kt:41–52](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduMappers.kt#L41-L52)、[RoadData.kt:15](../app/src/main/java/com/zouhu/speedlimit/domain/model/RoadData.kt#L15)、[BaiduCruiseProvider.kt:79–83](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L79-L83)。
- **条件：**区间APPROACH/INSIDE期间收到一次新的有效HTTP响应。
- **证据及推理：**映射生成默认NONE区间，整体替换旧road；不是“停止后没清”而是正常刷新清掉了应保留的累计。
- **驾驶影响：**平均/里程/时间归零，重新接近起点或圆盘消失，整段统计失真。
- **缺口/关联/方向：**关联VA-I02/I03/I04、VA-P03。回放跨30s刷新；建立经过身份核对的累计连续性，不无条件把旧interval复制给任意新道路。

<a id="VA-I02"></a>
#### VA-I02 起终点未配对且跨link长度公式错误
- **模块/首次/等级/状态：**IntervalTracker、CameraInfo；R3；P0；A 代码已确认。
- **代码：**[IntervalTracker.kt:26–43](../app/src/main/java/com/zouhu/speedlimit/domain/engine/IntervalTracker.kt#L26-L43)、[IntervalTracker.kt:101–108](../app/src/main/java/com/zouhu/speedlimit/domain/engine/IntervalTracker.kt#L101-L108)、[BaiduDtos.kt:29–35](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduDtos.kt#L29-L35)。
- **条件：**跨link、多个区间候选、缺少端点link信息。
- **证据及推理：**5/9各取最近，无区间组ID；同link且offset递增才取差，其他取两段车辆距离之和。500m/1500m前方直线反例得到2000m而非1000m。缺link还会映射为字符串0。
- **驾驶影响：**剩余距离、结束时机和适用区间错误。
- **缺口/关联/方向：**关联VA-C01、VA-I01/I03。先确认API真实端点语义和可用身份；不能把“换成距离之差”当通用于弯路/跨路的修复。

<a id="VA-I03"></a>
#### VA-I03 区间积分把缺速度/缺测时段当成可计算观测
- **模块/首次/等级/状态：**定位转换、BaiduCruiseProvider、IntervalEngine、IntervalTracker；R3；P0；A 代码已确认。
- **代码：**[MultiSourceLocationSource.kt:163–181](../app/src/main/java/com/zouhu/speedlimit/data/location/MultiSourceLocationSource.kt#L163-L181)、[BaiduCruiseProvider.kt:120–150](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L120-L150)、[IntervalEngine.kt:21–47](../app/src/main/java/com/zouhu/speedlimit/domain/engine/IntervalEngine.kt#L21-L47)。
- **条件：**位置GOOD但hasSpeed=false/速度精度差，或相邻样本相隔超过5s。
- **证据及推理：**无速度转0；区间只校验位置，把speed×dt积分且dt截断；APPROACH未持续按最新起点几何校正。
- **驾驶影响：**速度表隐藏但平均圆盘继续给出偏低值；漏时间/里程、进入结束延后，无法代表完整区段。
- **缺口/关联/方向：**关联VA-I01/I02/I05。定义缺测下何时中止可信累计；不能仅放大dt上限，未知速度外推同样会错。

<a id="VA-I04"></a>
#### VA-I04 NONE配合区间终点被显示为0m后进入区间
- **模块/首次/等级/状态：**CruiseViewModel、IntervalTracker；R3；P1；A 代码已确认。
- **代码：**[CruiseViewModel.kt:118–132](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L118-L132)、[BaiduCruiseProvider.kt:141–164](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L141-L164)。
- **条件：**区间结束后终点仍在800m内，或仅有终点、或刷新使phase回NONE。
- **证据及推理：**非INSIDE的INTERVAL统一当“进入”；NONE.distanceToStartM默认0；60s冷却只影响Tracker，不隐藏胶囊。
- **驾驶影响：**刚结束又提示0m后进入，造成重复/矛盾提示。
- **缺口/关联/方向：**关联VA-I01/I02。用终点后轨迹和仅终点fixture测试，按阶段/端点语义验证，不只修改文案。

<a id="VA-I05"></a>
#### VA-I05 最近普通摄像头可隐藏活动区间
- **模块/首次/等级/状态：**BaiduCruiseProvider、RoadDataMerger、CruiseViewModel、CruiseContent；R3；P0；A 代码已确认。
- **代码：**[BaiduCruiseProvider.kt:138–164](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt#L138-L164)、[CruiseViewModel.kt:118–124](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L118-L124)、[CruiseScreen.kt:587–629](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L587-L629)。
- **条件：**interval.phase=INSIDE，但最近摄像头为普通SPEED/MOBILE，或合并后摘要来自另一源。
- **证据及推理：**inside要求cameraType==INTERVAL；圆盘再次重复该门槛，活动区间和“当前最近提醒”混在一起。
- **驾驶影响：**正在区间测速时圆盘/剩余距离消失，不代表累计已经结束；平均判定还可能用另一对象限速。
- **缺口/关联/方向：**关联VA-D01/D02、VA-I03。独立验证活动区间与点位提醒共存，不靠把cameraType强制改INTERVAL遮掉普通测速点。

### 8.7 红绿灯

<a id="VA-L01"></a>
#### VA-L01 灯候选和缓存不足以证明属于眼前路口
- **模块/首次/等级/状态：**LampDynamicClient、BaiduHorizonProvider；R3；P0（先取证）；D 待道路验证。
- **代码：**[LampDynamicClient.kt:96–125](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/LampDynamicClient.kt#L96-L125)、[LampDynamicClient.kt:185–204](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/LampDynamicClient.kt#L185-L204)、[BaiduHorizonProvider.kt:141–151](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L141-L151)。
- **条件：**转弯/驶过路口、密集路口、低速、候选全在后方。
- **证据及推理：**缓存3s仅重算直线距离；前方集合空时回退所有候选；转换后丢linkId。WS异path也有直线距离回退，不能证明同路口。
- **驾驶影响：**可能显示上一座/另一方向灯；服务候选实际是否已过滤未知，不能写成已发生错误绿灯。
- **缺口/关联/方向：**关联VA-G02、VA-L02/L03。同步原始static/dynamic、路口视频、link/方向；先确认源语义再改变候选策略。

<a id="VA-L02"></a>
#### VA-L02 缺失或不一致时间戳使巡航灯无法可靠判龄
- **模块/首次/等级/状态：**LampDynamicClient、TrafficLightResolver；R3；P1；B 高可信风险。
- **代码：**[LampDynamicClient.kt:246–279](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/LampDynamicClient.kt#L246-L279)、[TrafficLightResolver.kt:21–39](../app/src/main/java/com/zouhu/speedlimit/domain/engine/TrafficLightResolver.kt#L21-L39)。
- **条件：**响应缺timestamp、方向条目的生成时间不同、手机时钟明显偏差或未来时间戳。
- **证据及推理：**缺timestamp回退now；所有方向取首条时间；未来时间使elapsed钳到0。正常有时间戳且同钟域时按period推进并耗尽隐藏，不能说一直保留旧灯。
- **驾驶影响：**旧响应被当新数据、相位延后或倒计时跳变。
- **缺口/关联/方向：**关联VA-L01/L03。缺时间戳与时钟偏差用离线fixture验证；不同方向timestamp语义需原始响应，不机械把每次now当校准。

<a id="VA-L03"></a>
#### VA-L03 导航灯在HUD重组时重建时间锚点与固定距离
- **模块/首次/等级/状态：**BaiduNavSource、NavTrafficLight、NavHud；R3；P1；A 代码已确认。
- **代码：**[NavUiState.kt:26–29](../app/src/main/java/com/zouhu/speedlimit/domain/model/NavUiState.kt#L26-L29)、[BaiduNavSource.kt:740–763](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L740-L763)、[NavHud.kt:534–543](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavHud.kt#L534-L543)。
- **条件：**SDK确实交付灯；灯值未变而ETA/速度等使HUD重组。
- **证据及推理：**模型无采样时刻/距离；HUD设timestamp=now、distance=100，重新构造单相位。
- **驾驶影响：**倒计时可能停住/回跳；300m门控无法表达真实距离。并非UI真实显示了100m。
- **缺口/关联/方向：**关联VA-L02、VA-O03。用户尚未确认该灯链可用；先拿到回调和时间语义，不借修时间锚点重新承诺已接受缺失的原生灯功能。

### 8.8 定位与道路匹配

<a id="VA-G01"></a>
#### VA-G01 位置GOOD与道路匹配置信度之间缺少第二道校验
- **模块/首次/等级/状态：**BaiduHorizonProvider、CruiseViewModel；R3；P0（先取证）；D 待道路验证。
- **代码：**[BaiduHorizonProvider.kt:258–272](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L258-L272)、[BaiduHorizonProvider.kt:354–380](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L354-L380)、[CruiseViewModel.kt:112–125](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L112-L125)。
- **条件：**平行路/高架层/匝道/漂移下返回低概率或不确定link。
- **证据及推理：**任意有效version position被接受；直接linkId命中不再核path；confidence只保存不门控；有position就valid。是否跨path复用linkId未证实。
- **驾驶影响：**若源绑错路，错误限速没有第二道阻断；不能断言百度必然错误，也不能仅凭100m门槛认定正常定位都有问题。
- **缺口/关联/方向：**关联VA-D02、VA-G02/G03。记录原始path/link/probability/dir/elevated和真实道路后再定阈值或关联规则。

<a id="VA-G02"></a>
#### VA-G02 缺失航向/精度被默认数值掩盖
- **模块/首次/等级/状态：**MultiSourceLocationSource、LocationQuality、HTTP/Horizon/Lamp输入；R3；P1；B 高可信风险。
- **代码：**[MultiSourceLocationSource.kt:163–181](../app/src/main/java/com/zouhu/speedlimit/data/location/MultiSourceLocationSource.kt#L163-L181)、[LocationQuality.kt:55–80](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationQuality.kt#L55-L80)、[BaiduHorizonClient.kt:57–79](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduHorizonClient.kt#L57-L79)。
- **条件：**GPS/FUSED不报告bearing/accuracy，或数值精度良好但实际发生漂移。
- **证据及推理：**hasBearing=false仍上传bearingDeg=0；非NETWORK缺精度默认30m，可判GOOD；质量层没有轨迹位移合理性校验。
- **驾驶影响：**方向未知被解释为北向，影响绑路/前向投影；平行路误匹配候选风险。
- **缺口/关联/方向：**关联VA-G01、VA-L01、VA-I03。先统计目标机实际缺字段频率和SDK对0方向的语义，不先强加所有低速/无bearing样本禁用。

<a id="VA-G03"></a>
#### VA-G03 旧定位重发被赋新时间，匹配回包龄期不等于采样龄期
- **模块/首次/等级/状态：**BaiduHorizonClient、BaiduHorizonProvider、LocationRepository；R3；P1；B 高可信风险。
- **代码：**[BaiduHorizonProvider.kt:314–331](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L314-L331)、[BaiduHorizonClient.kt:57–75](../app/src/main/java/com/zouhu/speedlimit/data/map/baidu/BaiduHorizonClient.kt#L57-L75)、[BaiduHorizonProvider.kt:258–264](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L258-L264)。
- **条件：**采样停止但旧点尚在60s窗口；之后GPS在另一位置恢复。
- **证据及推理：**sendLoc把loc.ts改now；新position刷新positionAt；UI恢复GOOD时不等待对应新匹配。
- **驾驶影响：**新GPS与旧道路结果短暂组合；定位失效期间UI仍有独立门控，不能声称旧限速必显示60秒。
- **缺口/关联/方向：**关联VA-P01、VA-D02、VA-M04/F06。测采样、上传、匹配、展示四个时间；静止重发合理需求与移动失星应分开验证。

### 8.9 端到端场景

<a id="VA-F01"></a>
#### VA-F01 重新搜索后返回会恢复旧pendingStart并启动新目的地
- **模块/首次/等级/状态：**MapChromeHost、NavSearchScreen、BaiduNavSource；R4；P0；A 代码已确认。
- **代码：**[CruiseScreen.kt:482–498](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L482-L498)、[CruiseScreen.kt:553–569](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L553-L569)。
- **条件：**A点击开始→320ms内重新开搜索→B算路成功→只点页面内返回。
- **证据及推理：**重开搜索取消启动effect但不清pendingStart；页面返回只showSearch=false，又触发startGuide，读取的是当前B路线。
- **驾驶影响：**没有再次确认开始B却进入B导航；不依赖SDK旧回调。
- **缺口/关联/方向：**关联VA-F02/F09、VA-N05。UI自动操作复现窄窗口；使当前启动意图与确认目标一致，不用延长delay掩盖。

<a id="VA-F02"></a>
#### VA-F02 启动等待内开启演示造成真实导航/演示双有效
- **模块/首次/等级/状态：**CruiseScreen、MapChromeHost、NavHud；R4；P0；A 代码已确认。
- **代码：**[CruiseScreen.kt:107–122](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L107-L122)、[CruiseScreen.kt:484–498](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L484-L498)、[CruiseScreen.kt:538–567](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L538-L567)。
- **条件：**点击开始后320ms内点演示；之后真实guide成功。
- **证据及推理：**显示优先navActive，HUD退出优先demo，系统返回优先navActive；开始时关闭demo早于等待窗口内的新操作。
- **驾驶影响：**第一次HUD退出不停止真实导航；系统返回停真导航后模拟路线/速度可能接管。
- **缺口/关联/方向：**关联VA-F01/F09。不是普通演示必然错误；验证互斥与退出一致性，不只修一个按钮分支。

<a id="VA-F03"></a>
#### VA-F03 Activity停止收集UI状态后MiMo没有新导航输入
- **模块/首次/等级/状态：**CruiseScreen、MapChromeHost、TtsPlayer、CruiseService；R4；P1；A 代码已确认。
- **代码：**[CruiseScreen.kt:102–106](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L102-L106)、[CruiseScreen.kt:526–534](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L526-L534)、[CruiseService.kt:48–60](../app/src/main/java/com/zouhu/speedlimit/service/CruiseService.kt#L48-L60)。
- **条件：**导航后Home/锁屏，Activity低于STARTED，随后需要新转向播报。
- **证据及推理：**collectAsStateWithLifecycle停止收集；MiMo唯一触发依赖UI nav字段；Service只处理定位/道路/通知。
- **驾驶影响：**App自有MiMo链不再发新指令，已播放一句继续不等于后台引导正常。若SDK另有语音不能据此说绝对静音。
- **缺口/关联/方向：**关联VA-N08、VA-F10/F11。需先确认产品后台引导要求，再以锁屏路线录音区分SDK/MiMo；不只搬一个CoroutineScope。

<a id="VA-F04"></a>
#### VA-F04 偏航成功未显式同步App路线几何
- **模块/首次/等级/状态：**BaiduNavSource、CruiseScreen、MapScreen；R4；P0（先运行取证）；B 高可信风险。
- **代码：**[BaiduNavSource.kt:712–719](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L712-L719)、[CruiseScreen.kt:168–179](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L168-L179)、[MapScreen.kt:922–940](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L922-L940)。
- **条件：**A偏航后SDK改走B；该重算只走guide回调，不再次触发原plan Handler的capture。
- **证据及推理：**onYawingSuccess只清reroute，App继续画state.route；普通导航回调更新turn/eta并不更新几何。
- **驾驶影响：**HUD新引导与App旧折线不符，可能与SDK新线并存。
- **缺口/关联/方向：**关联VA-N05、VA-M03、VA-F08。记录回调与路线hash；SDK是否复用原Handler未确认，不能说每次偏航必现。

<a id="VA-F05"></a>
#### VA-F05 第二次导航相同首值被旧去重缓存吞掉
- **模块/首次/等级/状态：**BaiduNavSource、NavUiState、NavHud；R4；P1；A 代码已确认。
- **代码：**[BaiduNavSource.kt:128–131](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L128-L131)、[BaiduNavSource.kt:612–615](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L612-L615)、[BaiduNavSource.kt:684–688](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L684-L688)、[NavHud.kt:562–565](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavHud.kt#L562-L565)。
- **条件：**旧会话末值40/60，stop后新会话首批仍40/60，期间无不同哨兵改变缓存。
- **证据及推理：**HUD清到0/null，lastSpeed/lastLimit未清；相同回调直接return。
- **驾驶影响：**有有效更新却显示0/无有效限速，直到数值变化；与第二次卡顿不是同一问题。
- **缺口/关联/方向：**关联VA-N06、VA-O02。用重复首值回放验证所有会话去重状态；SDK初始化哨兵可能掩盖，不代表代码闭环。

<a id="VA-F06"></a>
#### VA-F06 GPS样本停止时通知不随速度能力过期
- **模块/首次/等级/状态：**LocationRepository、CruiseViewModel、CruiseService；R4；P1；A 代码已确认。
- **代码：**[LocationRepository.kt:83–101](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationRepository.kt#L83-L101)、[CruiseViewModel.kt:83–90](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L83-L90)、[CruiseService.kt:52–59](../app/src/main/java/com/zouhu/speedlimit/service/CruiseService.kt#L52-L59)。
- **条件：**已有有效车速后GPS不再产生任何新sample，Service仍运行。
- **证据及推理：**status独立tick使仪表过期；通知只collect latest，不响应status变化。
- **驾驶影响：**巡航仪表隐藏速度，通知/锁屏仍写旧“当前车速”。若有新网络点或服务被停则结果不同。
- **缺口/关联/方向：**关联VA-M04、VA-F03。验证无新样本的时间推进，通知与仪表应消费同一有效性定义。

<a id="VA-F07"></a>
#### VA-F07 粗定位升级精确定位后旧订阅不补注册
- **模块/首次/等级/状态：**MainActivity、CruiseService、MultiSourceLocationSource；R4；P2；B 高可信风险。
- **代码：**[MainActivity.kt:96–107](../app/src/main/java/com/zouhu/speedlimit/ui/MainActivity.kt#L96-L107)、[CruiseService.kt:48–51](../app/src/main/java/com/zouhu/speedlimit/service/CruiseService.kt#L48-L51)、[MultiSourceLocationSource.kt:91–94](../app/src/main/java/com/zouhu/speedlimit/data/location/MultiSourceLocationSource.kt#L91-L94)、[MultiSourceLocationSource.kt:141–144](../app/src/main/java/com/zouhu/speedlimit/data/location/MultiSourceLocationSource.kt#L141-L144)。
- **条件：**只授粗定位并启动后，在系统允许精确定位，原PID和采样任务仍存活。
- **证据及推理：**GPS/FUSED只在建立流时按权限注册；onResume只看任一种权限/服务flag，已有locationJob跳过重建。
- **驾驶影响：**权限看似修正，仍只有网络定位，限速/车速不恢复，直到订阅或进程重建。
- **缺口/关联/方向：**关联VA-G02。必须记录PID与权限；撤销/降级导致系统杀进程时不能套用此路径。针对权限等级变化，而非每次onResume重启定位。

<a id="VA-F08"></a>
#### VA-F08 早期总览指令被较早排队的启动相机任务覆盖
- **模块/首次/等级/状态：**NavHud、BaiduNavSource、LiveBaiduMap；R4；P2；B 高可信风险。
- **代码：**[BaiduNavSource.kt:94–103](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L94-L103)、[MapScreen.kt:651–658](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L651-L658)、[NavHud.kt:447–461](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavHud.kt#L447-L461)。
- **条件：**guide已启动，在1.2s相机任务之前点总览。
- **证据及推理：**用户设置fullView=true，但启动effect只看navActive，继续newLatLngZoom车辆位置；不更新fullView。
- **驾驶影响：**若写入生效，地图回驾驶视角，按钮仍“取消总览”；SDK可能覆盖App写入，视觉结果需验证。
- **缺口/关联/方向：**关联VA-N04、VA-F04。验证新用户意图优先于旧自动任务，不再单调延长固定delay。

<a id="VA-F09"></a>
#### VA-F09 搜索页内返回与系统返回处理不同层级
- **模块/首次/等级/状态：**CruiseScreen、NavSearchScreen；R4；P2；A 代码已确认。
- **代码：**[CruiseScreen.kt:117–123](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L117-L123)、[CruiseScreen.kt:560–569](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L560-L569)、[NavSearchScreen.kt:354–356](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L354-L356)。
- **条件：**搜索/预览中键盘已隐藏后按系统返回。
- **证据及推理：**根BackHandler不知道showSearch；系统返回收起地图，页面返回只关搜索。
- **驾驶影响：**返回深度、预览保留和pendingStart处理不同；IME先消失的情况应单独看。
- **缺口/关联/方向：**关联VA-M03、VA-F01/F02。定义一致的取消意图和返回层级；不等于所有返回后都会自动启动，live=false已有取消保护。

<a id="VA-F10"></a>
#### VA-F10 guide布局启动任务未核对宿主RESUMED
- **模块/首次/等级/状态：**BaiduNavSource、NaviGuideHost；R4；P1；C 待运行验证。
- **代码：**[BaiduNavSource.kt:145–165](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L145-L165)、[BaiduNavSource.kt:482–507](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L482-L507)。
- **条件：**guide创建/布局等待阶段切后台；ON_PAUSE时guideStarted仍false，之后启动Runnable执行。
- **证据及推理：**observer此时不pause；Runnable只查附着/尺寸/当前view，随后调用onStart/onResume，不看owner状态。
- **驾驶影响：**可能在已暂停宿主上resume guide；若view未附着则可能布局超时，并非一定后台启动成功。
- **缺口/关联/方向：**关联VA-N03、VA-F03。真机记录生命周期与View身份，区分创建前/已附着/已started三种时机。

<a id="VA-F11"></a>
#### VA-F11 联网恢复不等于搜索和语音恢复，TTS失败也被去重
- **模块/首次/等级/状态：**NavSearchScreen、TtsPlayer、MapChromeHost；R4；P2；B 高可信风险。
- **代码：**[NavSearchScreen.kt:334–351](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L334-L351)、[TtsPlayer.kt:32–39](../app/src/main/java/com/zouhu/speedlimit/data/tts/TtsPlayer.kt#L32-L39)、[CruiseScreen.kt:526–534](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L526-L534)。
- **条件：**断网时请求失败，联网后查询/turn字段不变，或仍需要相同播报文本。
- **证据及推理：**联网不是effect key；TTS在网络成功前写lastText，失败后也保留。Horizon自身退避恢复不能触发这些模块。
- **驾驶影响：**地图数据恢复但搜索仍失败/当前语音没恢复；不能因此要求机械补播过期指令。
- **缺口/关联/方向：**关联VA-N01/N08、VA-P05。先定义“当前有效指令”和失败/已播放区别，验证断网恢复，不做无条件重放队列。

### 8.10 维护、配置与测试债

<a id="VA-E01"></a>
#### VA-E01 退役网关与实验入口仍增加维护成本
- **模块/首次/等级/状态：**AppGraph、SettingsRepository、data/gateway、backend、MapSceneController；R1；P3；A 代码已确认。
- **代码：**[AppGraph.kt:40–48](../app/src/main/java/com/zouhu/speedlimit/di/AppGraph.kt#L40-L48)、[AppGraph.kt:110–115](../app/src/main/java/com/zouhu/speedlimit/di/AppGraph.kt#L110-L115)、[SettingsRepository.kt:75–105](../app/src/main/java/com/zouhu/speedlimit/data/settings/SettingsRepository.kt#L75-L105)、[MapSceneController.kt:134–141](../app/src/main/java/com/zouhu/speedlimit/data/nav/MapSceneController.kt#L134-L141)。
- **条件：**新开发者按旧配置/旧日志理解活动路径或升级依赖。
- **证据及推理：**实际只监听directAk，但remote配置/入口仍在；applyNaviZoom、LampProbeClient无活动调用。SimNavSource仍用于演示，不能当死代码删除。
- **驾驶影响：**主要是理解和改错风险，不是已证明的运行卡顿源。
- **缺口/关联/方向：**关联VA-E02/E03。小步去除确认无用入口，保留必要迁移及RemoteProvider(null)当前离线用途；不顺手删后端资产或恢复网关。

<a id="VA-E02"></a>
#### VA-E02 测试覆盖与高风险运行链不匹配
- **模块/首次/等级/状态：**app/src/test及诊断；R1，后续各轮确认；P3；A 代码已确认。
- **代码：**[RemoteProviderTest.kt:104–198](../app/src/test/java/com/zouhu/speedlimit/provider/RemoteProviderTest.kt#L104-L198)、[IntervalTrackerTest.kt](../app/src/test/java/com/zouhu/speedlimit/domain/engine/IntervalTrackerTest.kt)、[RoadDataMergerTest.kt](../app/src/test/java/com/zouhu/speedlimit/provider/baidu/RoadDataMergerTest.kt)、[NaviSdkDependencyTest.kt:16–20](../app/src/test/java/com/zouhu/speedlimit/data/nav/NaviSdkDependencyTest.kt#L16-L20)。
- **条件：**以已有113测试或一次构建作为导航/道路正确性验收。
- **证据及推理：**测试主要覆盖纯逻辑/旧网关；未发现BaiduNavSource、CruiseScreen、MapScreen生命周期测试；live断言取得正限速不能证明道路正确。
- **驾驶影响：**关键跨链回归不能被当前测试捕获。
- **缺口/关联/方向：**关联全部P0/P1。借用旧RemoteProvider的阻塞/迟到响应测试方法，但不把旧测试绿当活动HTTP实现已通过。

<a id="VA-E03"></a>
#### VA-E03 旧directAk可覆盖新构建默认而缺少可见修正入口
- **模块/首次/等级/状态：**SettingsRepository、AppGraph、设置UI；R1背景核查；P2；B 高可信风险。
- **代码：**[SettingsRepository.kt:75–91](../app/src/main/java/com/zouhu/speedlimit/data/settings/SettingsRepository.kt#L75-L91)、[AppGraph.kt:40–48](../app/src/main/java/com/zouhu/speedlimit/di/AppGraph.kt#L40-L48)。
- **条件：**设备no-backup存储保留旧/错误direct_ak，安装了含新默认AK的构建。
- **证据及推理：**持久值优先于BuildConfig.HORIZON_AK；当前设置页无AK输入。
- **驾驶影响：**新包仍可能无道路数据；不能据此默认用户装错包或擅自清数据。
- **缺口/关联/方向：**关联VA-P04。先在设备只读确认配置来源和服务错误，迁移/清数据须另获授权，不将真实密钥写入本报告。

### 8.11 既有用户反馈现象，不作为本次根因结论

<a id="VA-O01"></a>
#### VA-O01 导航退出仍有图层、图钉、配色或比例尺残留
- **模块/首次/等级/状态：**共享导航/地图场景；R1背景；P1；C 待运行验证（现象已有用户反馈，根因待核）。
- **代码/记录：**[HANDOFF.md:39–50](HANDOFF.md#L39-L50)、[BaiduNavSource.kt:587–615](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L587-L615)、[MapSceneController.kt:95–126](../app/src/main/java/com/zouhu/speedlimit/data/nav/MapSceneController.kt#L95-L126)。
- **条件：**2.9.2开始导航后退出，用户记录仍残留。
- **证据及推理：**清理调用真实存在而效果未达预期；App overlay与native layer是不同来源。
- **驾驶影响：**巡航地图看起来仍导航，后续操作状态不清。
- **缺口/关联/方向：**关联VA-N02/N03/N04、VA-M03/M04。缺图层来源、返回值及时间序列；冻结期间只记录，不以增加清理次数当根因修复。

<a id="VA-O02"></a>
#### VA-O02 同进程第二次导航严重卡顿
- **模块/首次/等级/状态：**导航/地图原生会话；R1背景；P1；C 待运行验证（用户现象已记录，未独立复现）。
- **代码/记录：**[BUG_TRACKER.md:100–118](BUG_TRACKER.md#L100-L118)、[BaiduNavSource.kt:351–448](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L351-L448)、[BaiduNavSource.kt:564–618](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L564-L618)。
- **条件：**第一次流畅→退出不杀App→新目的地再次导航极卡→重启恢复。
- **证据及推理：**进程重置可恢复，不唯一指向native泄漏；没有第一/第二次heap、线程、GPU与FrameTiming对照。
- **驾驶影响：**连续导航功能不可依赖。
- **缺口/关联/方向：**关联VA-N02/N03/N04/N08、VA-M01/M02、VA-R04/R05/R06。获解冻授权后先定量复现和profile，不直接换宿主或归因某一候选。

<a id="VA-O03"></a>
#### VA-O03 导航显示开关与默认比例尺未达到用户预期
- **模块/首次/等级/状态：**导航显示配置、MapScreen；R1背景；P2（部分已接受）；C 待运行验证。
- **代码/记录：**[HANDOFF.md:43–48](HANDOFF.md#L43-L48)、[BaiduNavSource.kt:550–561](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L550-L561)、[MapScreen.kt:651–662](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L651-L662)。
- **条件：**开启onlyMainRoute/原生灯开关、启动后设置17.5 zoom，用户仍看到备选线/比例尺不对/无原生灯。
- **证据及推理：**当前调用确实存在；旧开发日志写未启用与源码冲突。配置开启不证明数据交付或渲染成功。
- **驾驶影响：**导航地图可读性/显示不符；原生灯缺失已被接受，HUD灯仍是独立链。
- **缺口/关联/方向：**关联VA-L03、VA-F08。只记录当前结果；默认日夜仍是工程选择，不据审查擅改样式或恢复setLevel。

<a id="VA-O04"></a>
#### VA-O04 搜索排序的近处优先未符合用户反馈
- **模块/首次/等级/状态：**NavSearchScreen；R1背景；P2；C 待运行验证（现象有用户记录）。
- **代码/记录：**[DECISIONS_AND_BOUNDARIES.md:157–164](DECISIONS_AND_BOUNDARIES.md#L157-L164)、[NavSearchScreen.kt:200–218](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L200-L218)。
- **条件：**健身房等广义类别附近点被远城点压后，或充电结果2.3km排在1.1km之前。
- **证据及推理：**本地/全国按名称包含判定选择拼接顺序；跨城能力通过不代表排序契约满足。没有该次原始响应，不能唯一归因某一行。
- **驾驶影响：**用户更容易选择不合适的远处地点。
- **缺口/关联/方向：**关联VA-S01。先定类别距离优先与跨城查询策略再回放，不在生命周期修复中顺手重写排序。

### 8.12 已修正或撤回的判断

<a id="VA-R01"></a>
#### VA-R01 撤回“双View必然错误，应直接合并地图”
- **模块/首次/等级/状态：**地图架构；R1提出、R2修正；等级不适用；E 已修正或已撤回。
- **代码：**[CruiseScreen.kt:174–177](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L174-L177)、[NavSearchScreen.kt:395–409](../app/src/main/java/com/zouhu/speedlimit/ui/nav/NavSearchScreen.kt#L395-L409)。
- **原条件/证据：**预览另建地图，R1由共享引擎风险倾向单View。
- **最终判断及影响：**独立预览用于不干扰常驻相机/过渡；双销毁是真缺口，双View兼容性需实机。贸然合并可能破坏已认可功能。
- **关联/方向：**VA-M01/M02。先最小修销毁并验证；单地图只作为未来有证据的选项。

<a id="VA-R02"></a>
#### VA-R02 撤回“所有不可用定位都立即清空道路数据”
- **模块/首次/等级/状态：**定位/Provider失效契约；R1建议、R2修正；等级不适用；E 已修正或已撤回。
- **代码：**[LocationQuality.kt:77–93](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationQuality.kt#L77-L93)、[LocationRepository.kt:83–114](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationRepository.kt#L83-L114)。
- **原条件/证据：**HTTP无效样本被忽略，R1提出统一清空。
- **最终判断及影响：**短时粗定位、原始可信点过期、显式停止不同；立即清屏会绕过抗闪断。原始5s过期与UI额外hold也需协调，不能草率选一个时刻。
- **关联/方向：**VA-P01、VA-G03。先定义输入语义与显示保持，再写时间边界测试。

<a id="VA-R03"></a>
#### VA-R03 撤回“必须完整sessionId状态机/SDK无取消只能排队”
- **模块/首次/等级/状态：**导航方案；R1至R2逐步修正；等级不适用；E 已修正或已撤回。
- **代码/能力：**[BaiduNavSource.kt:221–285](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L221-L285)；SDK方法证据见§4.2。
- **原条件/证据：**旧回调风险使R1优先建议会话代际；R2早期在未核SDK前考虑单在途排队。
- **最终判断及影响：**已确认removeRequestByHandler/removeNaviListener存在。局部请求身份/计数仍可用，但完整状态机、统一会话框架或队列不是先决条件。
- **关联/方向：**VA-N01/N05/N06。先核取消语义；取消与拒绝已入队结果互补，不将方法存在等同原生同步停止。

<a id="VA-R04"></a>
#### VA-R04 撤回“600ms verify就是所有第二次卡顿的根因”
- **模块/首次/等级/状态：**导航延迟清理推断；R1风险、R2限定；等级不适用；E 已修正或已撤回。
- **代码：**[BaiduNavSource.kt:609–611](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L609-L611)。
- **原条件/证据：**旧清理可覆盖新场景，容易被过度解释为二次导航通用根因。
- **最终判断及影响：**只有时序重叠才符合该机制；通常搜索/算路数秒后再进，需另找证据。固定等待更久也不是native完成屏障。
- **关联/方向：**VA-N04、VA-O02。用任务身份与时间戳验证窗口，不作唯一归因。

<a id="VA-R05"></a>
#### VA-R05 撤回“TTS每次导航永久泄漏一只player/就是卡顿主因”
- **模块/首次/等级/状态：**TTS资源判断；R1查证、R2明确限定；等级不适用；E 已修正或已撤回。
- **代码：**[TtsPlayer.kt:42–50](../app/src/main/java/com/zouhu/speedlimit/data/tts/TtsPlayer.kt#L42-L50)、[TtsPlayer.kt:92–95](../app/src/main/java/com/zouhu/speedlimit/data/tts/TtsPlayer.kt#L92-L95)、[CruiseScreen.kt:525](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L525)。
- **原条件/证据：**导航stop不release被文档列为疑似来源。
- **最终判断及影响：**替换和组合销毁都有release；没有数量递增证据。仍存在停止播放、底层请求取消、后台触发等独立问题。
- **关联/方向：**VA-N08、VA-F03/F11、VA-O02。用Call/MediaPlayer/内存证据判断，不移除正常TTS或把UI release当全部修复。

<a id="VA-R06"></a>
#### VA-R06 收紧“无scope.cancel必然永久泄漏”及disconnect直接永久取消建议
- **模块/首次/等级/状态：**MergedBaiduProvider；R1发现、R2方案及汇总精度限定；等级不适用；E 已修正或已撤回。
- **代码：**[MergedBaiduProvider.kt:47–78](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/MergedBaiduProvider.kt#L47-L78)、[AppGraph.kt:52–96](../app/src/main/java/com/zouhu/speedlimit/di/AppGraph.kt#L52-L96)。
- **原条件/证据：**无限collect缺终结被概括为每次切换永久保留旧图。
- **最终判断及影响：**缺明确终结可确认；是否不可GC还需外部引用链。另一方面同实例可disconnect后重用，永久cancel且不重建collector会破坏方案自身的恢复能力。
- **关联/方向：**VA-P04。区分暂停、重连、永久替换；这是修正表述/方案，不是新宣称当前代码已因cancel失效。

<a id="VA-R07"></a>
#### VA-R07 排除“没有manager/active=false就代表共享场景已经干净”
- **模块/首次/等级/状态：**导航停止策略；R1正常路径查证、R2边界限定；等级不适用；E 已修正或已撤回。
- **代码：**[BaiduNavSource.kt:409–426](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L409-L426)、[BaiduNavSource.kt:580–615](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L580-L615)。
- **原条件/证据：**为做幂等stop而考虑对无manager快速返回。
- **最终判断及影响：**创建失败或SDK自身结束也可能留下dirty scene；正常stop确实已清NavUiState。不能既跳过必要清理，又把残留全归为HUD未重置。
- **关联/方向：**VA-N02/N03/N04、VA-O01。幂等应以逻辑终态/清理归属定义，不是单个null判断。

<a id="part9"></a>
## 第九部分：现有正确设计与保护机制

| 设计/能力 | 已确认实现或证据 | 解决的问题 | 修改时必须保留的边界 |
|---|---|---|---|
| 定位单一Repository、多源选择 | MultiSourceLocationSource、LocationRepository，§2.2引用 | UI不直接散读LocationManager；带sticky减少跳源 | GOOD不等于绑路正确；不要为一个权限问题重写定位引擎 |
| 地图/道路/速度分级有效性与2.5s hold | [LocationQuality.kt:18–93](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationQuality.kt#L18-L93)、[LocationRepository.kt:83–114](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationRepository.kt#L83-L114) | 不用粗定位判限速；减少短失真闪烁 | 不能宣称所有下游均正确消费hasSpeed/age；修Provider需保留短时保持含义 |
| 定位启动防重入、监听注销 | [LocationRepository.kt:58–80](../app/src/main/java/com/zouhu/speedlimit/data/location/LocationRepository.kt#L58-L80)、[MultiSourceLocationSource.kt:146–152](../app/src/main/java/com/zouhu/speedlimit/data/location/MultiSourceLocationSource.kt#L146-L152) | 防普通重复启动和监听遗漏 | 不把权限等级刷新等同无条件重启整个Service |
| Horizon version和position超时 | [BaiduHorizonProvider.kt:300–331](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L300-L331) | 丢弃旧version、清缓存、未更新position过期 | 这是接收时间保护，不是上传GPS采样关联保证；HTTP没有同等实现 |
| Horizon失败清空与退避重连 | [BaiduHorizonProvider.kt:220–254](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L220-L254) | 网络恢复无需所有情形重启App | 不因缺socket代际校验删除正常重连；不承诺搜索/语音同步恢复 |
| 摄像头摘要整组同源 | [MergedBaiduProvider.kt:18–31](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/MergedBaiduProvider.kt#L18-L31) | 不直接拼两表导致重复；type/distance跟随所选源 | 仍需修非测速列表遮挡及独立interval/limit错配，不机械改成无条件并集 |
| Horizon同path signed-offset | [BaiduHorizonProvider.kt:384–401](../app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduHorizonProvider.kt#L384-L401) | 已通过点位过滤、距离方向有含义 | 不将HTTP无方向问题泛化成所有来源无保护 |
| 未知限速不判超速、无电子眼不标红 | [OverspeedDetector.kt:19–25](../app/src/main/java/com/zouhu/speedlimit/domain/engine/OverspeedDetector.kt#L19-L25) | 符合明确安全语义 | 拆限速对象不能悄悄改变“无电子眼不标红” |
| 严重超速提示音边沿触发 | [CruiseViewModel.kt:94–99](../app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt#L94-L99) | 不每帧beep | 距离回升/状态抖动仍可导致再次进入，不能据此声称完全无重复提醒 |
| 红绿灯period推进、耗尽隐藏 | [TrafficLightResolver.kt:21–39](../app/src/main/java/com/zouhu/speedlimit/domain/engine/TrafficLightResolver.kt#L21-L39) | 不超出已知相位无限延长；10000未知倒计时不展示 | 不将最后灯色永久续期；路口身份和时间锚点另验证 |
| UNKNOWN/OFF隐藏、黄闪正常分支 | [TrafficLightCapsule.kt:85–114](../app/src/main/java/com/zouhu/speedlimit/ui/component/TrafficLightCapsule.kt#L85-L114)、[TrafficLightCapsule.kt:174–195](../app/src/main/java/com/zouhu/speedlimit/ui/component/TrafficLightCapsule.kt#L174-L195) | 不把未知当有效通行灯 | 早期记忆中的黄闪缺陷不能当当前2.9.2事实 |
| 主地图常驻、预览fit隔离 | [CruiseScreen.kt:167–183](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L167-L183)、[MapScreen.kt:588–633](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L588-L633) | 保住主页/展开连续性，按实际viewport适配路线 | 不重建主View清残留，不默认合并预览 |
| 快照generation/active保护 | [MapScreen.kt:420–456](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L420-L456) | 旧快照不污染新位置/已销毁UI | 可借鉴局部归属检查思想，不复制成全项目大框架 |
| 普通导航交接停止GPS跟随并取消在途相机动画 | [MapScreen.kt:559–578](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L559-L578)、[MapScreen.kt:638–646](../app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt#L638-L646) | 避免常规每帧抢相机 | 一次性启动zoom与总览仍需协调，不把现有所有门控删掉 |
| stop主线程化、同步重入、心跳精确移除 | [BaiduNavSource.kt:456–480](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L456-L480)、[BaiduNavSource.kt:564–579](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L564-L579) | 减少线程违规和重复心跳 | 异步/跨会话仍有缺口，不能写成“完全无重入保护” |
| guide布局任务校验当前View身份 | [BaiduNavSource.kt:482–496](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L482-L496) | 已被替换View不继续启动 | 仍需宿主生命周期条件，不以身份检查替代RESUMED |
| guarded、NavTrace和RxJava依赖守护 | [BaiduNavSource.kt:621–635](../app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt#L621-L635)、[app/build.gradle:107–115](../app/build.gradle#L107-L115)、[NaviSdkDependencyTest.kt:16–20](../app/src/test/java/com/zouhu/speedlimit/data/nav/NaviSdkDependencyTest.kt#L16-L20) | 保护取证及已知缺类崩溃 | 不按“依赖精简”删除RxJava；guarded不等于根因消失，不建议继续无差别吞异常 |
| SDK取消/移除监听能力 | §4.2中的本地AAR签名 | 可用现有SDK能力缩小改造边界 | 当前App尚未完整使用，不得写成“已具备完善请求取消” |
| TTS替换/组合销毁释放 | [TtsPlayer.kt:42–50](../app/src/main/java/com/zouhu/speedlimit/data/tts/TtsPlayer.kt#L42-L50)、[CruiseScreen.kt:525](../app/src/main/java/com/zouhu/speedlimit/ui/screen/CruiseScreen.kt#L525) | 避免简单的每播放累积player | 停止、网络取消、后台数据触发是不同问题 |

<a id="part10"></a>
## 第十部分：后续开发路线

### 10.1 总原则：先授权与基准，再验证，再最小修改

当前阶段仍冻结修补。以下是用户决定启动下一版本后的候选顺序，并非全部必须修。建议先为本基线保存可复现的输入和真机度量，再按单个不变量分批修改，避免一次同时改SDK、宿主、数据模型、相机和样式而失去归因能力。

R1/R2的“HTTP边界→MapView销毁→导航”是架构隔离的实施顺序；R3/R4补充了更直接的P0数据/错误操作风险。最终执行可先建立相关测试，再按风险和可验证性选择，不机械照搬某一轮的前三名。

### 10.2 P0：驾驶信息与严重错误操作

| 候选批次/编号 | 为什么优先 | 前置依赖 | 可能影响 | 建议回归 | 是否需道路验证 |
|---|---|---|---|---|---|
| 限速对象与跨源一致性：VA-D01/D02 | 影响所有限速牌、点位提醒和区间阈值 | 明确当前link、点位、区间的适用对象及各源ID含义；准备源冲突fixture | ViewModel、胶囊、平均圆盘、未知降级 | road80/camera60、nearest无limit而远点有limit、来源新旧相反、不同道路 | 必须；模型反例可先离线 |
| 电子眼前后与漏报：VA-C01/D03 | 项目最高价值测速提醒可能误报/漏报 | 获得经过点前后原始列表与路线/方向信息 | Camera选择、800m门控、区间端点 | passed点距离回升、后点遮前点、Horizon仅OTHER而HTTP有SPEED | 必须；合并反例可先单测 |
| 区间连续性与计算：VA-I01/I02/I03/I05 | 正常刷新即破坏累计，错误平均数制造安全错觉 | 可控时间和响应替换、端点语义、缺速度定义 | 网络快照/累计分界、区间UI、阈值判定 | 跨刷新、跨link、缺端点、普通点更近、停车、缺速度、>5s间隙 | 必须；数值与阶段反例先离线 |
| 显式失效与旧结果拒收：VA-P01及VA-P02/P03 | 防新GPS/新行程搭旧道路 | 区分reset/短坏点/过期/停止；可取消Call测试 | 轨迹、首次detection、区间、抗闪断 | 坏点短保持、过期恢复、空样本、stop后迟到、IO/GPS写入交错 | 需要隧道/恢复回归；大部分先自动化 |
| 启动意图和演示互斥：VA-F01/F02 | 用户未再次确认目的地便启动、退出动作错误 | 控制320ms时间窗的UI测试；定义取消意图 | 搜索、预览、演示、HUD退出/系统返回 | A开始→重搜B→页面返回；开始→演示→两种退出；正常收起取消 | 不必上路，先静止真机 |
| 高后果但先取证：VA-G01、VA-L01、VA-F04 | 可能错路、错灯或新引导旧折线 | 原始位置/路口/route几何与SDK回调 | 绑路降级、灯筛选、地图绘制 | 平行路/匝道、转弯密集灯、偏航后几何同步 | G01/L01需道路，F04先SDK模拟再道路 |

不应凭“风险后果大”就给待道路项直接写代码。尤其不先定一个概率阈值、把所有来源取最低限速、或简单拼摄像头表来追求表面保守；这些都可能引入新误报。

### 10.3 P1：可靠性与生命周期

| 候选批次/编号 | 为什么/前置 | 影响范围 | 自动化或受控回归 | 真机/道路 |
|---|---|---|---|---|
| 导航失败闭环：VA-N01/N02/N03 | 用户显式重试应可完成；先核SDK失败销毁契约 | init/plan/start/stop、共享场景 | initFailed、同步throw、onCreate null、pause/stop throw；最终清理次数和终态 | 真机必须；无需第一步上路 |
| 请求/回调归属：VA-N04/N05/N06 | 旧操作不能覆盖新意图；取消语义先核实 | 多路线、选路、SDK listener、场景延时 | A/B乱序、SUCCESS/TO_NAVI、stop后补抓、旧结束回调；保留主线程和身份保护 | 真机必须 |
| 单一地图销毁：VA-M01 | 确定的所有权缺口，改动可局部 | 首页/展开、预览、首帧/快照、guide切换 | 每View创建/销毁一一对应；退出预览不销毁常驻View | 静止真机反复循环；暂不合并地图 |
| 后台与宿主时序：VA-F03/F10 | Service存活不代表导航完整；先确认后台语音产品需求 | guide生命周期、MiMo、锁屏/恢复 | 创建前切后台、已附着未started切后台、started切后台；新指令消费 | 真机必须，乘员记录路线音频 |
| 第二次首值和通知：VA-F05/F06 | 有效更新被吞/旧通知看似当前 | HUD、去重、status消费 | 旧末值等新首值；只有status变而latest不变 | 静止设备即可；道路辅助 |
| 位置来源及WS恢复：VA-G02/G03/P05 | 缺字段/旧点重发/连接交错 | 匹配上传、灯投影、网络恢复 | 无bearing/accuracy、旧采样新发送时间、旧socket在途认证 | 原始路测数据必要 |
| 灯时间：VA-L02/L03 | 正确锚点先于显示优化 | 多方向相位、HUD重组、300m门控 | 缺timestamp、未来timestamp、重复旧响应、ETA重组而灯不变 | 模型可自动；真实灯交付另验证 |
| 区间阶段文案：VA-I04 | 结束不能立即提示0m进入 | 胶囊与冷却 | 仅终点、结束后0/30/60s、刷新回NONE | 随区间路测 |

### 10.4 P2：边界与恢复体验

- VA-M03/M04、VA-S01、VA-F09：取消搜索、空查询、无定位时overlay撤下与返回深度；先确认产品是否保留非活动预览，避免用重建地图实现清空。
- VA-F07：权限升级订阅刷新；必须覆盖“PID不变”和“系统杀进程”两条路径，不每次onResume重启定位。
- VA-F08：早期总览与延迟相机的意图优先级；验证SDK是否接受App相机写入，不能只修HUD布尔值。
- VA-N07/N08、VA-F11：宿主detach、当前音频停止、失败重试/去重；先测具体引用/Call/当前有效文本，不把所有问题合成音频重写。
- VA-E03：只有确认旧设备配置覆盖才制定迁移；不得擅自清应用数据。
- VA-O03/O04：已接受或冻结的原生灯、样式、搜索排序不自动排期；重启前需产品裁决。

### 10.5 P3：维护性、测试与诊断

- VA-E01：活动路径明确后，单独整理确认无用的入口、过期注释和死函数；保留必要迁移、演示与离线占位。
- VA-E02：优先补当前直接HTTP实现和跨模块测试，不用重写所有纯逻辑测试制造工作量。
- VA-P04：区分connect/disconnect可恢复与永久释放；如果无法证明实际保留，不为“每个scope都要cancel”引入生命周期新Bug。
- 诊断应能关联“用户操作→当前意图→对象身份→SDK事件→最终显示”。现有日志不完整，见下一节。仅记录必要数据，位置日志和密钥不得误外发。

### 10.6 验收矩阵（建议，不是已经执行）

| 测试层 | 最小用例 | 可判定标准 |
|---|---|---|
| JVM纯模型/时间 | 限速冲突、Horizon仅OTHER、跨link500/1500、NONE终点、活动区间遇普通相机、灯phase耗尽 | 数值/对象/阶段符合明确定义；不得用null掩盖所有正常数据 |
| Provider可控异步 | 阻塞Call、取消后非合作返回、GPS读改写与HTTP交错、恢复后新轨迹、短坏点/长过期 | stop/reset后无旧提交；不取消正常重连；短hold与显式停止行为可区分 |
| UI/组件集成 | 320ms重开搜索、演示双有效、两种返回、早期总览、清空查询、dispose超时 | 当前意图唯一；退出确实停止目标guide；无旧回调访问销毁对象；地图/HUD模式一致 |
| SDK真机 | start失败、重复退出、A/B算路、SUCCESS/TO_NAVI、偏航、第二次首值、启动中后台 | 回调归属和顺序有日志；只销毁所属资源；路线几何与新引导一致 |
| 设备生命周期 | 粗→精、撤销、定位开关、Home、锁屏、进程重建、通知返回 | 记录PID；数据有效性在仪表/通知一致；后台新语音按产品要求工作 |
| 真实道路 | 主辅路/匝道/隧道、摄像头经过前后、长区间、密集路口转向 | 同步路牌/灯视频与原始响应；明确误报/漏报/错配位置和持续时间 |
| 连续会话性能 | 固定路线、固定等待，第一至多次导航；区分快速重进和数秒后重进 | 除是否卡顿外记录Java/native内存、GPU/帧时间、线程/对象数量；不要求所有缓存立刻回零，重点看稳定态与无持续增长 |

建议静止真机反复打开/关闭预览与导航至少20次作为初始回归样本，而不是统计可靠性保证。性能阈值应基于同设备基线确定；本报告未虚构FPS、内存回收比例或通过次数。

<a id="part11"></a>
## 第十一部分：未完成和待验证事项

### 11.1 没有覆盖或没有完成的工作

- 未动态运行本基线；没有安装、构建、Gradle重测或新的道路测试。
- 没有对SDK全部内部实现进行反编译审计；只确认局部接口签名，comapi调用效果未知。
- 没有证明onDestroy(false)、removeRequestByHandler、removeNaviListener是同步完成屏障；没有证明TrafficLightListener可用null安全清除。
- 没有独立复现NAV-09，未做heap dump、LeakCanary、native allocation、GPU或FrameTimeline对照。
- 没有验证全部Android版本、OEM后台策略、所有权限修改时是否杀进程、通知拉起是否复用原Activity。后者只列待核场景，不作为已确认第二Activity缺陷。
- 未审查后端历史业务的全部正确性、SDK许可/服务配额、完整隐私合规、发布签名/混淆安全；这些不是四轮目标。
- 未独立确认APK与代码提交的精确可追溯绑定。既有文档提供APK SHA256，但缺少构建commit嵌入，不能仅凭版本号证明二进制逐文件对应。

### 11.2 已知缺少的原始证据

| 证据 | 为什么需要 | 影响的问题 |
|---|---|---|
| 第一/第二次导航的完整生命周期、线程、heap/GPU/帧时间 | 区分native残留、App保留、重建/旧任务及SDK内部状态 | VA-O02、VA-M01/M02、VA-N02/N03/N08 |
| SDK算路取消与SUCCESS/TO_NAVI/选路/偏航事件序列 | 判断Handler取消覆盖范围、重算是否更新原plan回调 | VA-N05、VA-F04 |
| 原始GPS采样时刻、hasBearing/hasSpeed/accuracy、PID与权限 | 区分真实缺测、采样默认值、权限升级与重启 | VA-G02/G03、VA-I03、VA-F06/F07 |
| Horizon path/link/dir/probability/elevated/version及请求关联 | 判断主辅路/层级、ID复用、旧点新时戳 | VA-G01、VA-D02 |
| HTTP camera_list完整原始字段、经过点前后快照 | 确认方向过滤、offset范围、端点配对、点位限速 | VA-C01、VA-D01/D03、VA-I02 |
| static/dynamic灯link、每方向timestamp/phases及实灯视频 | 区分错路口、错时钟、未知相位与源未交付 | VA-L01/L02/L03 |
| 搜索当次nearby/suggestion结果与实际排序 | 不能只凭用户结果或字符串策略定位唯一根因 | VA-O04、VA-S01 |

### 11.3 现有日志不能自动满足以上证据要求

`NavTrace` 的guide、scene、camera、route等记录应保留，但没有覆盖所有请求/会话/对象身份。`JsonlDebugLogger` 仅记录有限字段：[JsonlDebugLogger.kt:14–23](../app/src/main/java/com/zouhu/speedlimit/data/log/JsonlDebugLogger.kt#L14-L23)。本基线活动装配 `BaiduCruiseProvider(BaiduCruiseApi(ak))` 没有传logger：[AppGraph.kt:104–107](../app/src/main/java/com/zouhu/speedlimit/di/AppGraph.kt#L104-L107)。因此不能看到类或设置字段存在，就承诺能导出每个道路/区间状态的完整轨迹。

未来验证所需日志建议包括：采样/发送/接收/展示时刻、请求/连接/guide/View身份、当前用户意图、源道路ID语义、摄像头原始类型与所选摘要、区间phase/里程/时间/长度、灯link和时间锚点。这里只列需求，本次未添加任何日志代码。

### 11.4 道路验证安全与证据纪律

由乘员记录同步视频和日志，或先对已有原始响应做离线回放；不需要为验证超速判定而实际超速，不应为了看HUD冒险操作。异常速度字段、乱序、超时、缺时间戳先在离线输入验证。真实灯只用于对照显示，不应据App灯态决定通行。

对于没有原始数据的项目，用“待验证”结案；不要编造路测图、SDK返回值、测试通过或性能提升百分比。

<a id="part12"></a>
## 第十二部分：新主开发模型接手指南

### 12.1 建议阅读顺序

1. 先读本报告§1、§4、§8.12、§10，明确版本、证据等级、撤回项和冻结状态。
2. 读现有 [README.md](README.md)、[PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md)、[DECISIONS_AND_BOUNDARIES.md](DECISIONS_AND_BOUNDARIES.md)、[HANDOFF.md](HANDOFF.md)。这些记录产品语义和用户反馈；遇到矛盾仍以当前代码为实现依据。
3. 读 [ARCHITECTURE.md](ARCHITECTURE.md)，同时对照本报告§2的纠偏：HTTP限速来源、预览第二张地图、SDK开关已调用、实际状态所有者。
4. 定位/巡航入口：MainActivity → CruiseService → AppGraph → LocationRepository/LocationQuality/MultiSourceLocationSource → 两个Provider → RoadDataMerger → CruiseViewModel。
5. 导航/地图入口：CruiseScreen → MapChromeHost/NavSearchScreen → BaiduNavSource/MapSceneController → NaviGuideHost/LiveBaiduMap → NavHud/TtsPlayer。
6. 数据计算入口：BaiduDtos/BaiduMappers、CameraInfo/RoadData/IntervalSnapshot、IntervalTracker/IntervalEngine、LampDynamicClient/TrafficLightResolver/TrafficLightCapsule。
7. 最后读现有测试和 [BUG_TRACKER.md](BUG_TRACKER.md)、[OPEN_QUESTIONS.md](OPEN_QUESTIONS.md)、[DEVELOPMENT_HISTORY.md](DEVELOPMENT_HISTORY.md)，把历史现象与本报告编号建立映射，不用旧开发日志替代当前实现。

主开发模型应使用链接导航到完整源码，而不是只阅读本报告截取的行。Git基线若已变化，先检查相关diff再沿用行号和结论。

### 12.2 已确定、不能随意推翻的边界

- 当前是百度地图/导航SDK，不是自研底图；不另加一套独立地图SDK造成重复依赖。
- 当前选择 `ADD_MAP=false`、自有地图与自研HUD；独立NavActivity和ADD_MAP=true实验不是活动基线。更换宿主需要重新决策，不能因本报告有风险就擅自实施。
- 主地图常驻和预览fit隔离有实际收益；先修明确生命周期缺口，不靠重建TextureMapView清残留。已弃用重建方案曾有白屏反馈。
- 不把BNMapController.setLevel当Map SDK zoom重新接入；未使用applyNaviZoom保留不表示可安全调用。
- 已认可的HUD尺寸、主页/地图过渡、模糊/边缘处理和样式，不在技术修复中顺手改动。
- 无电子眼不标红、未知限速不判超速、800m提醒范围、无“未知”提示文案、粗定位只用于地图，是已记录的语义；改变需明确裁决。
- 巡航车信车道未采购，不能靠解析承诺解决；导航drawable车道是另一能力。
- App当前直连百度/MiMo，backend是历史资产；不为了统一架构恢复默认网关。
- 包名/签名与百度AK相关；不改applicationId/namespace，不删除RxJava 1.x和依赖守护测试。
- local.properties注入的HORIZON_AK/MIMO_API_KEY会进入APK；不得把密钥写入Git、报告或可分发包。当前个人APK不能随意外发；本报告未读取或复制密钥值。
- 日夜默认day是当前工程实现，不代表用户已经最终选择永久日间；原生灯缺失、单指拖动限制和个性化地图安排都有既有决策，不自动重新立项。

### 12.3 可以优先信任的结论

可以直接沿当前代码复核：正常HTTP刷新把interval重置；跨link长度和的反例；限速字段混义；非测速Horizon表遮掉HTTP测速；两个MapView销毁入口；启动失败无回滚；stop异常可跳过destroy；pendingStart与demo交错；第二次速度去重缓存；通知不订阅status。这些是可达条件下的明确代码事实。

仍不能跳过条件：320ms窗口、相同首值且无中间哨兵、原进程权限升级、SDK是否重新通知plan Handler、原生地图是否接受某次相机写入，都是结论组成部分，不是可省略细节。

### 12.4 修改前必须自行确认的事项

- 任何指向NAV-09的归因，必须先有第一/第二次运行对照；不要以报告中的候选列表替代定位。
- SDK取消、解绑、destroy的实际语义；尤其不要猜boolean参数或不存在的接口。
- 两来源道路/摄像头/区间/灯的身份与时间字段，不能只用类名相似推断等价。
- 旧设备AK覆盖、权限重启、后台服务实际状态，需设备证据，不责怪用户装错包。
- 取消预览后的产品行为、后台导航语音要求、搜索排序策略，需沿当前产品记录确认。
- P0风险与P0已确认错误不是同一验证层；先建立可判定测试，再决定改动。

### 12.5 不应贸然扩大范围的改造

不要一次引入全局状态机、通用SessionManager、多模块/Hilt、独立导航Activity、统一地图引擎封装、全量Provider重写和新HUD。它们不是本报告的必要结论。三个最小技术边界仍是：所属资源的单一释放者、所属异步操作的有效提交边界、所属道路对象与采样时间的一致性；R4还要求当前用户操作意图互斥且可取消。

若局部方案需要跨多个类，应解释每条依赖为什么必要：例如修改限速语义必然触及Provider/模型/ViewModel/胶囊；单纯修双销毁不必改路线几何或视觉；补SDK取消不必重写搜索排序。新增测试接缝可局部注入时钟、调度器或请求能力，不为假想未来设计大型抽象。

### 12.6 开始下一版本之前的交接检查表

- [ ] 用户已明确授权解冻及本次修改范围；不是从本报告自动推导授权。
- [ ] 确认当前Git、版本和APK来源；保护未提交用户工作。
- [ ] 从§8选择本次问题ID，写清触发条件、目标不变量及不改变的功能。
- [ ] 阅读关联问题和E类修正，避免重做被否定方案。
- [ ] 先准备可控失败/时间/源冲突输入，必要时先取得SDK/道路原始数据。
- [ ] 对每一项区分“静态缺口修好”和“用户主症状消失”。
- [ ] 运行适当单测/UI/真机/道路回归，分别保存结果，不把构建通过替代行为验收。
- [ ] 记录未解决项和残余条件，不宣称整套导航或驾驶数据已可靠。

### 12.7 最终交接结论

Velora 2.9.2 的基础分层、定位能力门控和已验证视觉成果值得保留；最有价值的后续工作不是扩大功能，而是证明“当前操作、当前资源、当前道路对象、当前采样”之间的一致性。四轮审查已经给出了多项可定位的代码缺口和可验证反例，但没有提供一份替代真机/道路证据的完成证明。

**本文结束。四轮记录、修正条目、统一问题清单、保护机制、路线图与证据缺口均在同一文件中；没有任何源码修复被本报告隐含宣称为已完成。**


