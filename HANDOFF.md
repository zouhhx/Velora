# Velora（SpeedLimitMeter）任务交接手册 v3.0

> 交接日期：2026-11-10 · 取代 v1.0/v2.0
> 适用：接手继续开发 Android App 的工程师。本手册 + `prototype/cruise-ui.html` + 源码 + `docs/` 一起构成完整交接。
> **先回答"只给 HTML 够不够"：不够。** HTML 只是**视觉/交互参考**，它不含架构、API 集成、权限、崩溃坑、后端、数据源模式与已做的取舍。必须配合本手册与源码。且 HTML 与真机 App 已有差异（App 多了真实数据三模式、地图页、演示台数据源切换），以本手册第 8 节"真机现行规格"为准。

---

## 1. 产品口径（用户已确认，勿擅自改）
- 独立 Android GPS 限速测速仪，**无传统导航地图**（装饰性地图背景除外）。
- 三个核心数据需求：① **车道**：当前路几条车道、每条方向（不定位"我在哪条"）；② **电子眼**：瞬时/区间测速，提醒限速+距离（**第一优先级**）；③ **当前道路限速**：显示在仪表（点状即可）。
- **只关心当前/面前，不要前方远处拓扑、不要下一段路。**
- 主模式=自由巡航（无目的地）；**导航模式暂缓**。
- 限速无数据时：**不显示限速牌、也不显示任何"限速未知"文字**（用户明确要求去掉那四个字）；不判超速。
- 地图入口=**点击地图区域本身**（不是单独按钮）；当前为静态地图页，交互地图待 Android 类型 AK。
- 品牌名 **Velora**；包名 `com.zouhu.speedlimit`。
- 与 `D:\1\SpeedMeter`（加速计时）是**两个独立产品**，不复用代码。

## 2. 当前状态
已完成：Android 工程（Kotlin+Compose）、领域引擎+单测(38)、三种数据源（仿真/直连百度/网关）、GNSS+合规前台服务、百度巡航直连+网关、静态地图页、演示台、Velora 品牌、崩溃修复（真机验证）、后端网关(Node,163 测试)。
未完成/待外部：车信(lane_info)与超视距权限**待百度审批**（工单已提）；**交互地图**需另建 Android 类型 AK；**真机真实道路验收**待做；release 未签名；网关仅本地单实例。

## 3. 仓库结构 / 代码地图
```
D:\1\SpeedLimitMeter\
  app/src/main/java/com/zouhu/speedlimit/
    domain/model/      Enums(CameraType/LaneDirection/OverSpeedState/IntervalPhase/ConnectionStatus) GpsSample CameraInfo Lane IntervalSnapshot RoadData
    domain/engine/     OverspeedDetector IntervalEngine SpeedFilter LimitTransitionDetector DistanceFormat
    provider/          SpeedLimitProvider(接口) SimulationProvider RemoteProvider DemoState
    provider/baidu/    BaiduCruiseProvider
    data/location/     GnssLocationSource LocationRepository
    data/settings/     SettingsRepository(AppSettings, DataStore, noBackup 凭据)
    data/gateway/      GatewayApi GatewayConfiguration
    data/map/baidu/    BaiduCruiseApi BaiduDtos BaiduMappers CoordUtil
    data/log/          JsonlDebugLogger
    service/           CruiseService(前台 location)
    di/                AppGraph(providerFlow + attachUi/attachService)
    ui/                MainActivity CruiseViewModel
    ui/theme/          Color(SlmColors) Theme Type
    ui/component/      SpeedGauge LimitSign IntervalAvgCircle LaneGuide CameraCapsule StatusBadge ConnectionIndicator MapBackdrop
    ui/screen/         CruiseScreen DemoPanel MapScreen
  app/src/test/...     OverspeedDetectorTest IntervalEngineTest RemoteProviderTest (38)
  backend/             Node ESM 网关: src/{server,baidu,maps,cruise,stream,cache,coordinates,validation,errors}.js test/(163) examples/smoke.js .env(.example)
  prototype/cruise-ui.html   UI 视觉/交互参考
  docs/                见 §14
  build.ps1 test.ps1   构建/测试脚本
  dist/                Velora-preview-debug.apk（当前）, 旧包保留
```

## 4. 环境 / 构建 / 运行 / 测试
- JDK17：`D:\1\.tools\jdk17\jdk-17.0.13+11`（build.ps1 自动发现，勿改系统环境）。
- Android SDK：`C:\Users\USER\AppData\Local\Android\Sdk`（local.properties）。platforms 34/36.1，**无 35**。
- 版本矩阵（勿漂移，2025.x BOM 会拉 android-35 导致失败）：Gradle **8.13** / AGP **8.13.2** / Kotlin **2.2.20** / Compose BOM **2024.06.00** / core-ktx 1.13.1 / activity-compose 1.9.0 / lifecycle 2.8.2 / compileSdk **34** / minSdk **26** / targetSdk **34**。
- 构建：`powershell -ExecutionPolicy Bypass -File build.ps1` → `dist/Velora-preview-debug.apk`。
- 单测：`test.ps1`（38）。后端：`npm --prefix backend test`（163，无需 install）。
- 安装：`adb install -r dist/Velora-preview-debug.apk`。
- 首次 Gradle 同步走阿里云镜像（settings.gradle），无需代理；若需代理 Clash 127.0.0.1:7897。
- Git Bash 调 adb 时 `/sdcard` 等路径会被 MSYS 转换，用 `export MSYS_NO_PATHCONV=1`。

## 5. 三种数据源模式（演示台可切）
| 模式 | providerMode | 说明 |
|---|---|---|
| 仿真 | simulation | SimulationProvider，离线演示全部 UI 状态 |
| 直连百度 | direct（**默认**） | BaiduCruiseProvider 直连百度巡航API；AK 存 noBackup DataStore，默认预填用户开发AK |
| 网关 | remote | RemoteProvider → 本地/自有 Node 网关（AK 在服务端，安全推荐） |
- 切换：`AppGraph.useSimulation/useDirect(ak)/useRemote(url,token)`；设置变更经 `providerFlow`+`flatMapLatest` 自动重订阅。
- 真实车速：`useRealGps=true` 时用 GNSS，否则仿真车速。选 direct/remote 会自动置 useRealGps=true。
- **安全提示**：direct 模式 AK 在客户端（用户自选的便利换安全），勿公开分发带 AK 的包；生产用 remote。

## 6. 后端网关（backend/）
- 启动：`npm --prefix backend start`（读 `.env`：BAIDU_AK、GATEWAY_TOKEN、HOST=127.0.0.1、PORT=8787）。无第三方依赖。
- 手机联调：USB `adb reverse tcp:8787 tcp:8787`，App 网关地址 `http://127.0.0.1:8787` + token（.env）。公网需 HTTPS 反代+HOST 调整+服务端出口 IP 白名单。
- 接口（除 /health 外 Bearer）：`/capabilities` `/cruise/detect` `/cruise/refresh` `/stream/road`(SSE) `/poi/tips` `/poi/search` `/route/driving` `/geocode` `/coord/convert`。
- 巡航 body：sessionId + points[1..25]（旧→新、时间递增、最新≤15s）；上游节流 3s 跨会话共享；429 带 Retry-After。
- **SSE 只是 HTTP 巡航结果推送，不是超视距 WS 中继**（后者待审批+官方协议）。
- 详见 `docs/BACKEND_DELIVERY.md`。

## 7. API 预选研究结论（实测+官方，详见 docs/FALLBACK_ANALYSIS.md §9、API_ACCESS_AND_COST.md）
- **百度小客车巡航API**（HTTP 基础、个人自助无工单）：`api_cruise/v1/detection|refresh`；**必须传 point_list**（12 字段/点）；ext_info 位掩码 0x04 电子眼/0x10 车信/0x02 红绿灯；camera_list{type,speed_limit,position(lng,lat),linkid,offset}；**lane_info 需车信权限，个人基础 AK 实测不返回**（待工单）。
- 电子眼类型码：测速=1,40,41,53,58；移动=26；区间=5,9,54,55；其余(2闯红灯/6非机动车/8公交等)非测速。App 仅对测速类报"测速必报"。
- **百度超视距巡航**(WebSocket)：唯一给"自由巡航连续道路限速+前方拓扑+车信"，**高级服务需工单**，审批中；wss/心跳/错误码未公开，**不要猜地址**。
- **高德**：智能巡航**无车道**（AimlessModeListener 仅设施/电子眼）；车道 showLaneInfo 与路段限速 onUpdateNaviSpeedLimitSection 属**导航模式**；故自由巡航不选高德。
- **百度静态图** `staticimage/v2`：服务端 AK 有权限，实测返回 PNG → 用于地图页。center/marker 用 **bd09ll**（lng,lat）。
- 坐标：GPS=WGS84；百度返回 gcj02/bd09；`CoordUtil` 提供 wgs84→gcj02→bd09。

## 8. UI/交互现行规格（真机为准，HTML 为参考）
- 仪表弧：**startAngle=45°、sweep=270°**（缺口在右，右下→右上），与 HTML 一致；正常 mint→blue 渐变，超速红，SEVERE 闪烁。
- 限速牌：有值才显示（fade+scale）；**无值不显示牌也不显示文字**。
- 区间平均圆：出现时**仪表不缩小不上移**，平均圆放在仪表下方空档（BottomCenter）；HTML 同步改为 absolute bottom。
- 状态徽标：OVER="超速"红；SEVERE="超速·前方测速"闪；NORMAL/UNKNOWN **不显示**。
- 车道：底部常驻、只显方向不推荐、无数据隐藏；百度右→左数组**反转**为左→右显示。
- 电子眼胶囊：底部浮动升起（slideInVertically+fade），瞬时=相机图标/区间=秒表图标；mini 限速牌+距离+文案；驶过收起；无阴影。
- 装饰地图背景：竖屏**右上 38%×38%**、横屏右半；**等比裁切(slice)**缩放（非拉伸）；左缘+左下渐变淡化融入背景。
- **地图入口=点击地图区域**（map-hit 透明可点层），非按钮；进入 MapScreen（静态图+缩放+返回）。
- 主题：Apple 系统色、深/浅跟随系统；20:9；横屏避让挖孔。
- 演示台：右上"演示"按钮开合；含数据源三选、AK/网关配置、仿真控制、区间演示、阈值等。

## 9. 架构
- 分层：domain(model/engine) ← provider(抽象+三实现) ← data(location/settings/gateway/map/log) ← service ← ui；di/AppGraph 装配。
- `SpeedLimitProvider`：connect/disconnect/startCruise/stopCruise/updateLocation/observeRoadData/connectionStatus。UI 不接触厂商字段。
- `CruiseViewModel`：combine(roadFlow, connFlow, sim.demo, locationRepo.latest, settings) → `CruiseUiState`（StateFlow）→ Compose。
- 前台服务 `CruiseService`(type=location) 持有 GNSS→provider.updateLocation + 通知；Activity 与 Service 经 AppGraph attach/detach 共享 provider。

## 10. 权限 / 前台服务 / 崩溃教训（重要）
- 权限：ACCESS_FINE/COARSE_LOCATION、FOREGROUND_SERVICE(_LOCATION)、POST_NOTIFICATIONS、INTERNET。
- **崩溃坑1**：`LocationManager.requestLocationUpdates(...)` 不带 Looper 的重载会在调用线程建 Handler；在 Dispatchers.Default 协程里调用→`Can't create handler inside thread…Looper.prepare()` 闪退。**必须传 `Looper.getMainLooper()`**（已修）。
- **崩溃坑2**：Android12+ 前台服务须在 Activity **RESUMED** 后启动；onCreate 里直接 startForegroundService 会抛异常。已用 requestStart()+onResume 延迟（已修）。
- **坑3**：startForeground 用 try/catch 包裹，通知/FGS 受限优雅 stopSelf，不崩溃；通知被拒仅不显示通知。
- GPS 请求前校验 FINE 权限 + catch SecurityException（权限中途收回不崩）。

## 11. 已知限制 / 待办
- 车信/超视距待审批 → 真实车道/连续限速/前方拓扑暂缺；获批后接 `BaiduCruiseProvider` 的 lane_info 与超视距 WS（按同 version/pathId 对齐）。
- 交互地图需 **Android 类型 AK**（绑包名+SHA1，自助无工单）接百度地图 SDK；当前仅静态图。
- release 未签名；真机真实道路验收待做；网关单实例、不共享限流/缓存。
- 旧备份/旧 APK 含原开发 AK，仅本地私密保存；建议控制台轮换 AK+收紧白名单。

## 12. 测试 / 验收
- 单测 38（引擎+RemoteProvider）、后端 163。
- 真机路试清单：城市/快速路/高架/主辅路/高速；电子眼提醒距离/类型、区间三段、超速三档、未知态不报、车道方向、断网恢复、后台存活、拒通知不崩。
- 详见 docs/TEST_PLAN.md。

## 13. 备份 / 回滚
- 交接前全量备份：`D:\1\SpeedLimitMeter-before-backend-20261110-122319.zip`（823 文件）+ 同名 `.manifest.json`（SHA-256）。
- 回滚：停服务/构建→当前目录移走留存→解压 ZIP 到 D:\1（勿直接覆盖）。

## 14. 文档索引
docs/TASK_BOOK.md(原始任务书) · RESEARCH_REPORT.md · PROVIDER_COMPARISON.md · BAIDU_PROTOCOL.md(超视距协议) · API_ACCESS_AND_COST.md(权限/成本/咨询清单) · BAIDU_TICKET.md(工单) · FALLBACK_ANALYSIS.md(§9 选型+实测) · AMAP_RESEARCH.md · OPEN_QUESTIONS.md · ANDROID_ARCHITECTURE.md · TEST_PLAN.md · BACKEND_TASK_BRIEF.md · BACKEND_DELIVERY.md

## 15. 接手决策树
1. 读手册+打开 HTML+跑 build/test 确认环境。
2. 真机装包路试，修 UI/提醒偏差（对照 §8）。
3. 等百度审批：车信→接 lane_info；超视距→WS 中继（先拿官方 wss/心跳/错误码）。
4. 交互地图：建 Android 类型 AK→接地图 SDK→替换 MapScreen 静态图。
5. 生产化：remote 网关+HTTPS+签名 release+轮换 AK。
6. 每轮更新 PROJECT_STATUS.md。

## 16. 设计红线（勿违反）
- 不加回"限速未知"文字；未知=不显示牌。
- 地图入口=点地图区域，不做单独按钮。
- 区间平均出现时仪表不缩不移。
- 仪表弧缺口在右（45°/270°）。
- 车道只显方向不推荐；不定位"我在哪条"。
- 只关心当前，不做前方远处拓扑/下一段路（除非超视距获批且用户要求）。
- 保住已认可的视觉区域，只改点名处；无框无阴影沉浸、Apple 色、文字克制。