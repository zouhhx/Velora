# HANDOFF.md — Velora v2.9.5(37) 交接基线

> 版本：**2.9.5 / versionCode 37**；**当前开源发行基线**（2026-11-29）。
> 分支：`main`；tag `v2.9.5`；代码提交见 tag；无 remote。
> 产物：公开发行包 `D:/1/Velora-v2.9.5-public.apk`（仅地图 AK）；`dist/Velora-preview-debug.apk` 仍是 2.9.4/36 历史封版。
> 自动化：JVM **193 / 0 failures / 2 live skipped**；`lintDebug` **0 errors**；instrumentation 4/4（SM-S9210 历史记录）。
> `dist/` 仍按 `.gitignore` 不纳入 Git；只在本机保留最终 APK。
>
> **2026-11-26 开源加固**：基于 v2.9.4 完成开源脱敏、双 AK 加密配置与高级服务过期降级；**2026-12-01 Git 历史已重写并清理身份信息**。详见 `POST_2.9.2_IMPLEMENTATION_STATUS.md` §19。`VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 仅做了一处用户名路径脱敏。
>
> **2026-11-29 稳定测试基线**：`main` 合入稳定数据流/速度计动效提纯（`5948aac`）；JVM **193 / 0 / 2**、lint 0；`exp/nav-activity` 已结项为架构硬边界失败并清理 NavActivity 代码；tag `v2.9.4` 不移动，`dist/` 不覆盖。详见 POST §30 与 `EXP_NAV_ACTIVITY.md` §10。
>
> **2026-11-29 v2.9.5 开源发行**：`versionName 2.9.5 / versionCode 37`；本地 tag `v2.9.5`；公开包 `D:/1/Velora-v2.9.5-public.apk` 只带 `baidu.map.ak`，`HORIZON_AK/SK` 与 `MIMO_API_KEY` 为空；`dist/` 不覆盖。

---

## 1. 一句话现状

Velora 的巡航主链、2.9.3 地图/配额/AUTH 收口、2.9.4 的 F10/F01/F02/G03 加固均已完成并封版；v2.9.5 为当前开源发行基线（稳定数据流 + 速度计动效）。当前**不主动改业务代码**。下一轮只应在拿到实车道路日志后，重启 `VA-C01`/`VA-G01`/`VA-L01` 等道路项。

## 2. 当前事实

| 项 | 值 |
|---|---|
| 版本 | **2.9.5 / 37** |
| tag | **`v2.9.5`**（发布 commit） |
| 代码提交 | 见 tag `v2.9.5` |
| 公开发行包 | `D:/1/Velora-v2.9.5-public.apk`（仅地图 AK） |
| APK SHA-256 | `902c81b1a8025f5ba64aea8dae089bcbb137d58f813a3b06b6f2d329a91fc54f` |
| 单测 | 193 / 0 / 2 |
| lint | 0 errors |
| instrumentation | 4/4（上一轮 SM-S9210） |
| `dist/` Git 状态 | 被 `.gitignore` 排除，不在 tag 中 |

## 3. 59 条 VA 状态

- **35** 代码已修改，等待验证
- **3** 已验证：M01、M03、F08
- **6** 部分解决：D02、L02、E02、E01、F01、F02
- **5** 暂缓：C01、M02、O01、O02、O03
- **3** 尚未开始：L01、G01、F04
- **7** 不再适用/已撤回

> 计数与 `POST_2.9.2_IMPLEMENTATION_STATUS.md` §11 完全一致；MAP-01–06 是独立验收组，不并入 59 条。

## 4. 2.9.3 / 2.9.4 已收口

### 2.9.3（35）

- 退出导航后绿边、路线、原生气泡已清：`clearRouteLayer` + POPUP/ROUTE_SPEC/UGC + `showTrafficMap(false)`。
- HTTP detection 静止节流：`CruiseRequestPolicy`；302 退避 15 分钟。
- `[AUTH]` 日志脱敏 ak/sk/token/uid。
- 非调试包 `pageSizeCompat` 不弹 16 KB 警告；调试包仍有开发者提示。

### 2.9.4（36）

- **F10**：`GuideStartGate`；`onStart/onResume` 前必须宿主 RESUMED，否则 abort。
- **F01**：320ms 启动 token 到点复查 `showSearch/live`，拒绝即失效。
- **F02**：原真实导航/演示互斥已随地图演示入口移除；真实导航启动与退出门控保留。
- **G03**：`HorizonLocStamp` 保留真实 `loc.ts`；超 60s/未来 5s 拒绝；envelope `ts` 仍为发送时间。
- 装机冒烟：主页定位/限速、真实导航启停正常；极窄窗口与道路 `loc.ts` 留日常顺路观察。

## 5. 已证实的 SDK/架构边界（不要当 Bug 修）

1. **退出导航后底图 POI 与单指拖动不恢复**（MAP-01）：`BaiduMapSDK_Map-Navi:9.0.2` + `ADD_MAP=false` 下，`setNaviMapMode(NORMAL)`、`handleMapThemeAndScene(1)`、`resetMapOverlays()` 均成功返回，视觉仍不恢复；按总报告 §12.2 **不重建 TextureMapView**。
2. **导航中只显主路线不可用**（MAP-04）：`carnavi:9.0.2` 的 .so 未实现 `JNIGuidanceInterface.setIsOnlyDisplayMainRoute` JNI；调用已移除，接受现状。
3. **导航中单指拖动无效**：共享引擎相机/手势边界；不修。
4. **16 KB**：`libapp_BaiduNaviApplib.so` 仍 4 KB；保留 `pageSizeCompat`，等百度 SDK。
5. **同一进程长时间连续导航卡顿**（O02）：未定位、未修；短时二次导航冒烟正常，不等于长时压测通过。

## 6. 开发暂停与重启条件

- 当前开发**暂告一段落**，不再开新功能、不做无证据重构。
- 只有拿到**实车道路日志/原始响应**后，才重启：
  - `VA-C01`：HTTP `camera_list` 前后向语义；
  - `VA-G01`/`VA-G03`：绑路置信度/旧点时间；
  - `VA-L01`/`VA-L02`：灯候选/时间戳；
  - `VA-D02`/`VA-F04`：源冲突/偏航几何。
- 重启前先读 `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 对应条目；报告保持只读。
- 不跑在线百度 API 测试，避免日配额；道路采集按 `VA_C01_CAMERA_CAPTURE_FORMAT.md`。

## 7. 关键文件与日志

- 导航桥：`data/nav/BaiduNavSource.kt`、`MapSceneController.kt`
- 启动门控：`data/nav/GuideStartGate.kt`、`ui/nav/NavStartGate.kt`、`ui/nav/NavStartWindow.kt`
- HTTP 节流：`provider/baidu/CruiseRequestPolicy.kt`
- Horizon 时间：`data/map/baidu/HorizonLocStamp.kt`
- 日志：`diag/nav-trace.log`、`diag/camera-trace.jsonl`、`diag/horizon-diag.log`
- 诊断：设置 → 诊断 → 导航诊断/导出日志；正常巡航日志自动写，不需要一直开诊断页。

## 8. 安全

- `[AUTH]` 已脱敏；但历史日志曾含明文 AK/SK/token，应删除旧日志并在百度控制台**轮换 HORIZON AK/SK**。
- APK 含 HORIZON/MiMo 凭据，不外发。

## 9. 绝对不要做

- 不要重建/条件移除 `TextureMapView`。
- 不要重新接入 `setIsOnlyDisplayMainRoute`（JNI 缺失）。
- 不要在没有实车数据时实现 C01 前向过滤、L01 灯归属、G01 置信度阈值。
- 不要把 2.9.4 的 debug 包当 release 包；不得改 `applicationId`/签名。
- 不要用 M03/N06/N07 代替 MAP-01/02 的视觉验收。
