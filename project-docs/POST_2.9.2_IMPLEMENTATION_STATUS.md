# POST_2.9.2_IMPLEMENTATION_STATUS.md

> 从 **v2.9.2** 起的长期累计实施记录。不是 v2.9.3 专属文件，后续版本继续在本文件追加，不重建、不清空。
>
> 代码基准：`main` / `v2.9.2`，起始 HEAD `6cbbb45`，应用代码基线 `bbdc2a6`，`versionCode=34`。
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

## 2. 批次总览

| 批次 | 版本/提交 | 范围 | 自动化结果 | 真机/道路 |
|---|---|---|---|---|
| B1 | `930784b`（post-2.9.2，未发版） | D03/I01/I04/I05/F05/F06/N09/M01/M04；P01 部分；E02 部分 | `testDebugUnitTest` 118 tests / 0 failures / 2 skipped；`assembleDebug` 成功 | 未执行 |

## 3. 本批实际变更

### 3.1 VA-D03 Horizon 非测速相机遮蔽 HTTP 测速提醒
- 文件：`app/src/main/java/com/zouhu/speedlimit/provider/baidu/MergedBaiduProvider.kt`
- 变更：摄像头源从“Horizon 列表非空”改为“Horizon 存在测速类相机”；只有非测速相机时回退 HTTP 摄像头摘要。
- 测试：`RoadDataMergerTest` 新增 1 条；当前 6 条通过。
- 仍缺：真实 Horizon 只返回 OTHER 而 HTTP 有测速点的道路样本；未真机。

### 3.2 VA-I01 HTTP 刷新重置区间累计
- 文件：`app/src/main/java/com/zouhu/speedlimit/provider/baidu/BaiduCruiseProvider.kt`
- 变更：刷新后用 `carryIntervalAcrossRefresh` 按“端点 rawType + linkId + offset”保留同一区间累计；APPROACH 要求起点仍在，INSIDE 任一端点仍在即可。`startCruise` 清空上一行程，避免跨行程 carry。
- 测试：`BaiduCruiseIntervalCarryTest` 4 条通过；覆盖端点仍在/不在、APPROACH 起点/仅终点、NONE。
- 仍缺：真实 30s 刷新、跨 link、终点缺失的路测；I02/I03/I05 仍未完成。

### 3.3 VA-I04/I05 区间展示由 phase 驱动
- 文件：`app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt`
- 变更：`inside`/`approaching` 改由 `road.interval.phase` 决定，不再要求 `cameraType==INTERVAL`；phase=NONE 不再显示“进入区间 0m”；inside 时普通测速点更近也不再隐藏平均圆盘。
- 测试：编译通过；未新增 UI 单测。
- 仍缺：胶囊图标仍取最近相机类型，可能出现“测速图标 + 区间文案”的视觉不一致；需真机确认是否接受。

### 3.4 VA-F05 第二会话首值去重
- 文件：`app/src/main/java/com/zouhu/speedlimit/data/nav/BaiduNavSource.kt`
- 变更：`stop()` 重置 `lastSpeed/lastLimit`，新会话首批相同值不再被丢弃。
- 测试：未新增自动化；需第二次导航真机。

### 3.5 VA-F06 通知速度随 status 过期
- 文件：`app/src/main/java/com/zouhu/speedlimit/service/CruiseService.kt`
- 变更：Provider 更新仍只跟随 `latest`（避免重复轨迹点）；通知改为 `combine(latest, status)`，status.speed 失效时不再显示旧车速。
- 测试：未新增自动化；需锁屏/停止 GPS 真机。

### 3.6 VA-N09 navActive 纳入 combine
- 文件：`app/src/main/java/com/zouhu/speedlimit/ui/CruiseViewModel.kt`
- 变更：`_navActive` 成为第 5 个 combine 输入；`setNavActive()` 本身即可触发 CruiseUiState 重算。
- 测试：未新增自动化；需静止/无新定位场景真机。

### 3.7 VA-M01 TextureMapView 双销毁
- 文件：`app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt`
- 变更：增加 `mapDestroyed` 一次性标记；`onDispose` 与 `onRelease` 都走 `destroyMapOnce()`，只执行一次 pause/destroy；同步清 holder。
- 测试：未新增自动化；需 20 次预览/导航循环与 View 计数。

### 3.8 VA-M04 定位失效时旧 Marker/Polyline
- 文件：`app/src/main/java/com/zouhu/speedlimit/ui/screen/MapScreen.kt`
- 变更：路线同步移到定位早退之前；`hasPosition=false` 或 target=null 时删除 Marker；路线为空时删除 Polyline。
- 测试：未新增自动化；需关闭 GPS/隧道真机。

### 3.9 VA-P01 部分解决
- 文件：`BaiduCruiseProvider.kt`
- 变更：`startCruise()` 清空旧 RoadData/track/latest，避免新行程继承上一段。
- 未解决：`stopCruise()` 清理、空样本显式 reset、迟到响应拒收仍属于 P01/P02/P03，未在本批完成。

### 3.10 VA-E02 部分解决
- 新增 `BaiduCruiseIntervalCarryTest`（4 条）与 `RoadDataMergerTest` 1 条；测试总数 113 → 118。
- 仍缺：导航会话、MapView 生命周期、Compose UI、真实 SDK 回调测试。

## 4. 全量 VA 索引（59 条）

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
| VA-N09 | 导航仲裁状态未作为combine输入 | A/P2 | 代码已修改，等待验证 | post-2.9.2 / 930784b | CruiseViewModel 把 _navActive 纳入 combine，setNavActive 本身即可触发重算。 |
| VA-M01 | 同一TextureMapView有两个销毁所有者 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | MapScreen 为 TextureMapView 增加一次性 destroy 标记；onDispose 与 onRelease 不再重复 pause/destroy。 |
| VA-M02 | 双地图预览与共享native引擎的实际兼容性 | C/P2 | 尚未开始 | — |  |
| VA-M03 | 退出搜索预览不等于取消预览路线 | A/P2 | 尚未开始 | — |  |
| VA-M04 | 定位失效阻断Polyline删除并保留旧位置Marker | A/P2 | 代码已修改，等待验证 | post-2.9.2 / 930784b | MapScreen 先同步路线再处理定位早退；hasPosition=false 时删除旧 Marker，路线清空时删除旧 Polyline。 |
| VA-S01 | 搜索序号和销毁没有覆盖全部异步出口 | B/P2 | 尚未开始 | — |  |
| VA-P01 | HTTP旧道路与轨迹缺少完整失效语义 | A/P0 | 部分解决 | post-2.9.2 / 930784b | startCruise 现在清空旧 RoadData/track/latest；stop 清理与迟到响应拒收仍未实现。 |
| VA-P02 | 取消HTTP协程不阻止在途同步请求回写 | A/P1 | 尚未开始 | — |  |
| VA-P03 | HTTP响应与GPS重算的读改写可能互相覆盖 | B/P1 | 尚未开始 | — |  |
| VA-P04 | MergedProvider内部collector没有明确终结边界 | B/P3 | 尚未开始 | — |  |
| VA-P05 | Horizon连接回调未核对socket代际 | B/P1 | 尚未开始 | — |  |
| VA-D01 | 当前路限速、点位限速和区间限速共用字段 | A/P0 | 等待产品决策 | — | 需先定“道路限速/点位限速/区间阈值”的显示与缺失语义。 |
| VA-D02 | 跨源拼装没有对象和字段新鲜度一致性 | A/P0 | 尚未开始 | — |  |
| VA-D03 | Horizon非测速摄像头可遮掉HTTP测速提醒 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b | MergedBaiduProvider 的摄像头源改按“是否存在测速相机”选择；非测速 Horizon 列表不再遮蔽 HTTP 测速提醒。 |
| VA-C01 | HTTP附近摄像头被解释成前方摄像头 | A/P0 | 尚未开始 | — | 先取证：需经过点前后原始 camera_list、弯道/平行路数据。 |
| VA-I01 | 正常HTTP刷新覆盖整段区间累计 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b | BaiduCruiseProvider 在 HTTP 刷新时按端点身份保留区间累计；startCruise 清空上一行程状态，避免跨行程 carry。 |
| VA-I02 | 起终点未配对且跨link长度公式错误 | A/P0 | 尚未开始 | — | 先取证：需 API 端点语义与跨 link 区间原始数据。 |
| VA-I03 | 区间积分把缺速度/缺测时段当成可计算观测 | A/P0 | 等待产品决策 | — | 需先定缺速度/缺测时段的平均速度策略。 |
| VA-I04 | NONE配合区间终点被显示为0m后进入区间 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | CruiseViewModel 的区间文案改由 interval.phase 驱动；phase=NONE 时不再显示“进入区间 0m”。 |
| VA-I05 | 最近普通摄像头可隐藏活动区间 | A/P0 | 代码已修改，等待验证 | post-2.9.2 / 930784b | 区间 inside 不再依赖最近摄像头类型；普通测速点更近时，平均圆盘仍按 phase 显示。 |
| VA-L01 | 灯候选和缓存不足以证明属于眼前路口 | D/P0 | 尚未开始 | — | 先取证：需 static/dynamic 原始候选、路口视频与 link/方向。 |
| VA-L02 | 缺失或不一致时间戳使巡航灯无法可靠判龄 | B/P1 | 尚未开始 | — |  |
| VA-L03 | 导航灯在HUD重组时重建时间锚点与固定距离 | A/P1 | 尚未开始 | — |  |
| VA-G01 | 位置GOOD与道路匹配置信度之间缺少第二道校验 | D/P0 | 尚未开始 | — | 先取证：需原始 path/link/probability/dir/elevated 与真实道路。 |
| VA-G02 | 缺失航向/精度被默认数值掩盖 | B/P1 | 尚未开始 | — |  |
| VA-G03 | 旧定位重发被赋新时间，匹配回包龄期不等于采样龄期 | B/P1 | 尚未开始 | — |  |
| VA-F01 | 重新搜索后返回会恢复旧pendingStart并启动新目的地 | A/P0 | 尚未开始 | — |  |
| VA-F02 | 启动等待内开启演示造成真实导航/演示双有效 | A/P0 | 尚未开始 | — |  |
| VA-F03 | Activity停止收集UI状态后MiMo没有新导航输入 | A/P1 | 尚未开始 | — |  |
| VA-F04 | 偏航成功未显式同步App路线几何 | B/P0 | 尚未开始 | — | 先取证：需 SDK 偏航回调序列与 route hash。 |
| VA-F05 | 第二次导航相同首值被旧去重缓存吞掉 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | BaiduNavSource.stop() 重置 lastSpeed/lastLimit，避免第二次导航首批相同值被去重吞掉。 |
| VA-F06 | GPS样本停止时通知不随速度能力过期 | A/P1 | 代码已修改，等待验证 | post-2.9.2 / 930784b | CruiseService 通知改为 latest + status 组合；GPS 样本停止、status 过期后不再显示旧车速。 |
| VA-F07 | 粗定位升级精确定位后旧订阅不补注册 | B/P2 | 尚未开始 | — |  |
| VA-F08 | 早期总览指令被较早排队的启动相机任务覆盖 | B/P2 | 尚未开始 | — |  |
| VA-F09 | 搜索页内返回与系统返回处理不同层级 | A/P2 | 尚未开始 | — |  |
| VA-F10 | guide布局启动任务未核对宿主RESUMED | C/P1 | 尚未开始 | — |  |
| VA-F11 | 联网恢复不等于搜索和语音恢复，TTS失败也被去重 | B/P2 | 尚未开始 | — |  |
| VA-E01 | 退役网关与实验入口仍增加维护成本 | A/P3 | 尚未开始 | — |  |
| VA-E02 | 测试覆盖与高风险运行链不匹配 | A/P3 | 部分解决 | post-2.9.2 / 930784b | 新增 5 条数据链测试（IntervalCarry 4 + Merger 1）；导航/Compose/地图生命周期仍无自动化覆盖。 |
| VA-E03 | 旧directAk可覆盖新构建默认而缺少可见修正入口 | B/P2 | 尚未开始 | — |  |
| VA-O01 | 导航退出仍有图层、图钉、配色或比例尺残留 | C/P1 | 等待设备或真实道路验证 | — | 用户已记录现象；根因未核，需图层来源/返回值/时序证据。 |
| VA-O02 | 同进程第二次导航严重卡顿 | C/P1 | 等待设备或真实道路验证 | — | 用户已记录现象；根因未核，需第一/第二次 heap/GPU/帧时间对照。 |
| VA-O03 | 导航显示开关与默认比例尺未达到用户预期 | C/P2 | 暂缓处理 | — | 部分结果用户已接受；当前不作为数据链首批。 |
| VA-O04 | 搜索排序的近处优先未符合用户反馈 | C/P2 | 等待产品决策 | — | 需先定距离/相关度与跨城保留策略。 |
| VA-R01 | 撤回“双View必然错误，应直接合并地图” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R02 | 撤回“所有不可用定位都立即清空道路数据” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R03 | 撤回“必须完整sessionId状态机/SDK无取消只能排队” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R04 | 撤回“600ms verify就是所有第二次卡顿的根因” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R05 | 撤回“TTS每次导航永久泄漏一只player/就是卡顿主因” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R06 | 收紧“无scope.cancel必然永久泄漏”及disconnect直接永久取消建议 | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |
| VA-R07 | 排除“没有manager/active=false就代表共享场景已经干净” | E/— | 不再适用/已撤回 | — | 原报告已撤回；不重新采用。 |

## 5. 本轮未处理/待决策/待验证（摘要）

- **下一批数据语义**：VA-D01/D02（限速对象与跨源来源）、VA-D03 已完成但需真实组合、VA-C01（HTTP 前向过滤需道路取证）。
- **区间剩余**：VA-I02（起终点配对/跨 link 长度）、VA-I03（缺速度策略，需产品口径）、VA-I04/I05 已完成代码但需真机视觉确认。
- **Provider**：VA-P01 仅部分；VA-P02/P03 未开始（迟到响应、读改写覆盖）。
- **导航**：VA-N01/N02/N03/N04/N05/N06/N07/N08 未开始；N09 已改。
- **启动意图**：VA-F01/F02 未开始；这是下一批 UI 状态优先候选。
- **地图**：VA-M01/M04 已改待验证；M02/M03/S01 未开始。
- **道路/真机取证**：VA-C01、I02、L01、L02、G01/G02/G03、F04/F07/F08/F10、O01/O02。
- **暂缓/产品裁决**：VA-O03（部分已接受）；VA-O04（排序策略待定）。

## 6. 新问题

- 本批未新增 VA 编号。
- 实现备注：VA-I04/I05 的胶囊图标仍由 `road.cameraType` 决定，可能在“区间内普通测速点更近”时出现图标/文案不一致；已记录为待真机视觉确认，不另立编号。

## 7. 下次核对清单

- [ ] 逐项确认 B1 的 9 个代码修改 VA + 2 个部分解决 VA 是否有真机/道路证据；没有则保持当前状态。
- [ ] 对照总报告检查是否有 VA 被遗漏或重复；本文件表格应始终为 59 行。
- [ ] 每次提交后更新对应 VA 的 commit、测试与缺口。
- [ ] 发版前核对：已解决项是否有验收依据；部分解决项是否仍保留剩余路径；未处理项是否明确。
