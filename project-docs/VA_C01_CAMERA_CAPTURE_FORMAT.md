# VA-C01 原始 camera_list 采集格式（v1，v3.0.0 / 38 现行）

> 目的：为“HTTP 附近摄像头被解释成前方摄像头”提供可复核的原始证据，再决定是否实现前向过滤。
> 本文只定义**采集与分析口径**，不代表已经实现过滤，也不代表任何阈值已获批准。
> 代码入口：`data/log/CameraTrace.kt`、`data/log/CameraTraceJson.kt`、`data/map/baidu/BaiduCruiseApi.kt`。
> 分析脚本：`tools/camera_trace_analyze.py`。
> 当前基线：**v3.0.0 / 38**；C01 的「前向过滤 / 航向夹角判断」仍处于“采集器可用、暂缓实现”。
> **2026-12-06 更新（`a19f41f`）**：已落地**保守本地过点淘汰** `domain/engine/PassedCameraTracker`（30s 刷新窗口内双通道淘汰；**禁止淘汰区间起终点 `rawType == 5/9`**；静止/蠕行 `<1.5 m/s` 永不淘汰）。因此 §1 第 3 条与 §6 的“只做已驶过点淘汰”选项已**部分实现**，但该实现为**代码与单测通过、待真实道路路测验证**；§6 其余选项（航向夹角/道路方向判断、`cameraAhead` 选择逻辑重构）仍未实现。

## 1. 为什么需要单独采集

当前代码对 HTTP 摄像头的处理是（post-2.9.2 / B3 之后）：

1. `BaiduCruiseApi` 请求 `detection`/`refresh`，返回 `routes[].camera_list`；
2. `BaiduMappers.toRoadData()` 对**全部**测速类相机算 haversine 直线距离，取最近的一台；
3. `BaiduCruiseProvider.recomputeCameraDistances()` 每个 GPS 帧重算距离；**`a19f41f` 起新增 `PassedCameraTracker` 保守本地淘汰已驶过的点状测速相机**（不淘汰区间 5/9、静止/蠕行不淘汰），但**仍不做航向夹角/道路方向的前后判断**；
4. `cameraAhead = nearest != null`，UI 再叠加 800m 门控。

因此只要缓存列表里还有一台已经被驶过的相机，它仍可能被当成“前方”。但是否真的发生、发生多久、服务端是否已经预筛过方向，**代码本身无法证明**。VA-C01 要的是这三类证据：

- 服务端返回的 `camera_list` 在请求时刻是否已包含“身后/侧后”相机；
- 两次响应之间，最近相机被驶过后还会被选中多少帧、距离是否回升；
- 弯道、平行路、对向路时 `linkid/offset/position` 是否足以区分。

## 2. 采集实现（debug-only）

- 仅 `BuildConfig.DEBUG` 构建启用；release 不初始化、不写文件。
- 文件：`getExternalFilesDir("diag")/camera-trace.jsonl`（无外部存储时回退 `filesDir/diag`）。
- 写入点：
  - `BaiduCruiseApi.call()` 成功后写一行 `camera_list`（原始 body + 解析后的字段）；
  - `BaiduCruiseProvider.updateLocation()` 对可用定位最多 1 Hz 写一行 `gps`。
- 安全性：
  - **不记录请求 URL/AK**（AK 只在 URL query 中，trace 只接收 origin/direction/speed/point_list）；
  - 写入全部 `runCatching`，磁盘满/序列化异常不会影响巡航请求；
  - 单文件超过 8 MB 轮转为 `camera-trace.jsonl.1`（只保留一份旧文件）。
- 导出：设置 →「关于」→ 连点版本号 7 次 →「开发者选项」→ 导航诊断与日志 → **分享 camera trace**；或 `adb pull /sdcard/Android/data/com.zouhu.speedlimit/files/diag/camera-trace.jsonl`。

## 3. 行格式（JSONL，一行一个 JSON 对象）

### 3.1 `meta`（每次进程启动一行）

| 字段 | 类型 | 说明 |
|---|---|---|
| `v` | int | 格式版本，当前 `1` |
| `kind` | string | `meta` |
| `ts` | long | 写入时刻（epoch ms） |
| `app` | string | `versionName(versionCode)` |
| `device` | string | `MANUFACTURER MODEL` |
| `android` / `sdk` | string/int | 系统版本 |

### 3.2 `camera_list`（每个 HTTP 响应一行）

| 字段 | 类型 | 说明 |
|---|---|---|
| `v` / `kind` / `ts` | int/string/long | 版本、`camera_list`、响应写入时刻 |
| `endpoint` | string | `detection` 或 `refresh` |
| `req.origin` | string | 请求起点，`lat,lng`，**WGS84** |
| `req.gps_direction` | int | 请求航向角（度） |
| `req.speed_mps` | double | 请求速度 |
| `req.coord_type` / `ret_coordtype` | string | 固定 `wgs84` / `gcj02` |
| `req.point_count` | int | 轨迹点数 |
| `req.point_list` | string | 原样请求轨迹（`;` 分隔） |
| `resp.status` / `resp.message` | int/string | 百度返回状态 |
| `resp.routes[].route_id` | string | 路线 ID |
| `resp.routes[].data_version` | string | 数据版本 |
| `resp.routes[].distance` | int | 路线长度 |
| `resp.routes[].linkids` | string | 路线 link 串 |
| `resp.routes[].camera_count` | int | 本条路线相机数 |
| `resp.routes[].camera_list[]` | object | 原始条目，见下表 |
| `raw.bytes` | int | 原始 body 字节数（截断前） |
| `raw.truncated` | bool | 是否超过 262144 字符被截断 |
| `raw.body` | string | 原始响应体（保留未建模字段） |

`camera_list[]` 条目：

| 字段 | 类型 | 说明 |
|---|---|---|
| `type` | int | 百度原始类型码（1/5/9/26/40/41/53/54/55/58 见 `CameraType`） |
| `priority` | int | 原始优先级 |
| `position` | string | `lng,lat`，**GCJ02** |
| `linkid` | long | link ID |
| `offset` | int | link 内偏移（米） |
| `speed_limit` | int/null | 相机自身限速；`null` 表示缺失（不要填 0） |

### 3.3 `gps`（可用定位，最多 1 Hz）

| 字段 | 类型 | 说明 |
|---|---|---|
| `ts` | long | 定位采样时间（epoch ms） |
| `wall_ts` | long | 写入时刻 |
| `lat` / `lng` | double | **WGS84** |
| `has_fix` / `has_position` | bool | 是否有定位/可用位置 |
| `bearing` / `has_bearing` | double/bool | 航向；缺失时为 0 且 `has_bearing=false` |
| `speed_mps` / `has_speed` | double/bool | 速度；缺失时不要当 0 |
| `accuracy_m` / `has_accuracy` | float/bool | 精度 |
| `source` | string | `GPS` / `FUSED` / `NETWORK` / `UNKNOWN` |

> 坐标纪律：请求 `origin` 与 `gps` 是 WGS84；相机 `position` 是 GCJ02。分析时必须先把 GPS 转 GCJ02 再算距离（与 `BaiduMappers` 一致），否则在中国境内会有数百米系统偏差。

## 4. 采集流程（一次路测）

1. 安装**当前 debug 构建**（`app/build/outputs/apk/debug/app-debug.apk`，v3.0.0 / 38）；`dist/Velora-preview-debug.apk` 是封版包，debug 采集仍用 app-debug。
2. 打开 App，确认巡航启动、限速/相机有数据；确认 `diag/camera-trace.jsonl` 已生成（可在诊断页看到 tail；诊断页入口：设置 →「关于」→ 连点版本号 7 次 →「开发者选项」）。
3. 按以下场景驾驶，保持 App 在前台巡航：
   - **S1 直线单相机**：接近一台测速相机，驶过它，继续直行 ≥ 20s；
   - **S2 弯道**：经过一个带测速点的弯道（最好能看出相机在弯前/弯后）；
   - **S3 平行/对向路**：主辅路或对向车道有相机，车辆不驶入该路；
   - **S4 连续相机**：两台测速相机相距 200–800m，依次驶过。
4. 每个场景至少覆盖 **一次 `detection` 和一次 `refresh`**（移动中约 30s 一次；场景持续 ≥ 60s 即可）。
5. 结束后：设置 →「关于」→ 连点版本号 7 次 →「开发者选项」→ 导航诊断与日志 → **分享 camera trace**；把 `camera-trace.jsonl` 原文件发回（不要截图、不要只发 tail）。

## 5. 分析口径

```bash
python tools/camera_trace_analyze.py camera-trace.jsonl --json camera-trace-summary.json
```

输出含义：

- `server_direction_mix`：响应时刻，服务端列表里“前方 ≤60° / 侧向 60–90° / 身后 >90°”的相机数量与距离分布。
  - 如果 `behind>90` 长期为 0，说明服务端可能已按方向预筛；本地再加硬过滤的收益与风险要重新评估。
  - 如果存在大量 `behind>90` 且距离很近，说明本地必须处理“驶过后仍在前方”的语义。
- `selection.selected_behind_within_800m`：当前代码在 800m 门控内仍把身后相机当成“前方”的帧数——**这是 VA-C01 的直接症状证据**。
- `pass_profiles`：每台相机被选中多少帧、其中多少帧已在身后、最近距离多少。
  - `min_distance_m` 很小且 `behind_frames > 0`，说明“驶过后仍选中”确实发生。
- `behind_examples`：具体时间点、距离、航向差，便于和行车记录/地图对照。

**90° 只是统计口径，不是过滤阈值。** 报告不会据此建议一个角度；真正的规则必须由 S1–S4 的分布和漏报风险共同决定。

## 6. 决策门槛（满足才进入实现）

在以下证据齐备前，VA-C01 保持“暂缓/仅采集”：

1. 至少 3 个场景、合计 ≥ 10 次有效 `camera_list` 响应；
2. 能回答“服务端是否已预筛方向”；
3. 能回答“驶过后仍被选中的持续时间和距离范围”；
4. 能区分“同 link 后方点”“平行路/对向路点”“弯道前后点”三类，而不是只按直线距离；
5. 明确漏报风险：任何过滤规则必须证明不会把前方 800m 内的测速点丢掉。

满足后再决定：
- 只做“已驶过点淘汰”（依赖 `linkid/offset` 与轨迹进度），还是
- 增加航向夹角/道路方向判断，还是
- 只修 `cameraAhead` 的选择逻辑，不动服务端列表。

## 7. 已知限制

- HTTP 响应约 30s 一次，`gps` 1 Hz；两者时间戳可对齐，但请求在途时间未单独记录（只有写入时刻）。
- `raw.body` 超过 262144 字符会截断；正常 `camera_list` 远小于此。
- 不采集 Horizon 的相机列表（C01 只针对 HTTP 链路）。
- 文件只保留当前 + 一份 `.1` 轮转；长途路测请及时导出。
- 分析脚本的坐标转换是 `CoordUtil` 的 Python 复刻；如后续算法变更，需要同步。
