# 导航闪退调查与单手机取证方案

- 日期：2026-11-15
- 状态：**调查中，未定位根因，未修改导航修复逻辑**
- 约束：用户路测只能带一部手机，不能 ADB；日志必须应用内生成、崩溃后仍保留、可在应用内导出。

---

## 1. 目前有什么证据、缺什么

### 已有

- 代码 + G0 探针：`ADD_MAP=false` 只在**模拟导航**下验证过；真实导航从未跑通。
- 2.3.8 用户反馈：点击“开始导航”闪退；但没有 Java/native 栈。
- 代码中的高风险路径：
  - 搜索预览页有第二个 `TextureMapView`；
  - 点击开始导航后，搜索页关闭 + 320ms 后创建/启动 guideView；
  - guideView 可见、全屏、位于常驻地图下方；
  - 真实导航 `IS_REALNAVI=true`、`ADD_MAP=false`；
  - guideView 由 Compose `AndroidView` 承载，可能在重组/退出时被 detach。
- 现有日志点：`NavTrace` 记录 init/auth/route/guide/lifecycle/search dispose/stop；**没有心跳，没有进程退出原因，没有可导出的报告**。

### 缺什么

- 崩溃发生的**最后阶段**：算路？onCreate？attach？layout？onStart？onResume？
- 崩溃类型：Java / native / ANR / 低内存 / 被系统杀？
- 是否与第二个 `TextureMapView` 销毁时序有关？
- 真实导航参数是否被 SDK 接受？

没有这些，不能确定根因，也不能“凭感觉”改导航宿主。

---

## 2. 本轮新增的取证能力（2.3.9）

### 2.1 导航心跳（nav-trace.log）

`BaiduNavSource` 增加 2 秒心跳，guide 激活期间持续写入：

```text
[HEARTBEAT] started=true resumed=true attached=true size=1080x2340
            route=359 idx=0 state=TURN speed=42 limit=60
```

崩溃后，最后一行心跳就是“死前状态”。如果是 native crash，Java 未捕获异常处理器不会执行，但心跳已经落盘。

同时补充：

- `GUIDE start request`：simulate/naviInited/routeReady/route 点数/paths 数/tabs 数/selected/activity；
- `GUIDE layout attempt`：每次等待布局的 attached/width/height；
- `LIFE`：Activity 的 ON_CREATE/START/RESUME/PAUSE/STOP/DESTROY；
- `HOST attach/remove`：guideView 何时被加入/移出 Compose 宿主；
- `ROUTE plan request` / `capture paths/tabs` / `selectRoute`；
- `NAVI onArriveDestination/onStartYawing/onYawingSuccess/onNaviGuideEnd`；
- `APP`：版本/设备/Android 版本。

日志文件：`Android/data/com.zouhu.speedlimit/files/diag/nav-trace.log`（外部私有目录，崩溃后保留）。

### 2.2 进程退出原因（NavDiagActivity）

新增 debug-only 页面：**设置 → 诊断（debug）→「导航诊断 / 导出日志」**。

它会收集：

1. `nav-trace.log`（含心跳、导航生命周期、崩溃栈）；
2. `crash.log`（Java 未捕获异常）；
3. `horizon-diag.log`（如果存在）；
4. **Android `ApplicationExitInfo`**（API 30+）：
   - 最近 20 次进程退出；
   - 时间、reason（CRASH / CRASH_NATIVE / ANR / LOW_MEMORY / SIGNALED…）、status、importance、description；
   - `traceInputStream`（如果系统提供，可能是 native tombstone/ANR trace）。
5. 设备、Android 版本、App 版本。

页面提供「分享日志」按钮，通过系统分享面板发微信/文件传输，不需要 ADB。

### 2.3 使用方式（单手机）

1. 装上 2.3.9 debug APK；
2. 正常复现导航闪退；
3. 重新打开 App → 设置 → 诊断（debug）→「导航诊断 / 导出日志」；
4. 点「分享日志」，把生成的 `nav-diag-*.txt` 发回来。

如果 App 崩溃后无法再次启动，先尝试重启手机再打开；同时 `nav-trace.log` 仍在应用私有目录，只要不清数据/卸载就还在。

---

## 3. 当前高风险路径（待日志验证，不是结论）

| # | 假设 | 代码证据 | 如何验证 |
|---|---|---|---|
| 1 | 真实导航 + `ADD_MAP=false` 在 native `onCreate/onStart` 崩溃 | G0 只验证模拟导航；`startGuide` 直接 `IS_REALNAVI=true` + `ADD_MAP=false` | 心跳最后停在 `onCreate begin`/`onStart begin`；`ApplicationExitInfo` 为 CRASH_NATIVE |
| 2 | 搜索页第二个 TextureMapView 销毁与 guide 启动并发 | `NavSearchScreen` 有独立 MapLayer；`showSearch=false` 后 320ms 启动 guide | 日志出现 `search preview dispose` 与 `GUIDE onCreate` 时间过近；隔离测试“先销毁再启动” |
| 3 | guideView 在 Compose 宿主中被 detach/重挂 | `NaviGuideHost` 用 AndroidView 动态 add/remove；guideView 可见但位于地图下方 | 日志 `HOST attach/remove` 紧邻崩溃；心跳 attached=false |
| 4 | 真实导航参数/路线状态不完整 | `routeReady` 在 SUCCESS 即 true；`selectRoute` 异步 | 日志 route/paths/tabs/selected + `onCreate/onStart` 结果 |
| 5 | 两个 TextureMapView + guideView 导致内存/GPU 压力 | 常驻地图 + 搜索地图 + native guide | `ApplicationExitInfo` LOW_MEMORY；心跳后进程被杀 |
| 6 | Activity/主题/生命周期不兼容 | Compose Activity + `manager.onCreate(a, ...)` | 日志 `LIFE`、`GUIDE onCreate failed` |
| 7 | 其他（TTS/权限/音频焦点） | 概率较低 | 日志/退出原因排除 |

---

## 4. 下一步

1. 用户用 2.3.9 复现一次并导出 `nav-diag-*.txt`；
2. 先看 `ApplicationExitInfo` 的 reason：
   - `CRASH_NATIVE` → 重点看 native tombstone/最后一个 GUIDE 日志；
   - `CRASH` → 看 `crash.log` Java 栈；
   - `ANR` → 看 trace；
   - `LOW_MEMORY` → 先处理双地图/内存；
3. 如果 native 且停在 onCreate/onStart：做隔离构建（模拟导航 / 真实导航 + 先销毁搜索地图 / guide 隐藏 vs 可见 / ADD_MAP true vs false）；
4. 只有拿到栈或稳定复现条件后，才改导航宿主；
5. 不在没有证据时把“SUCCESS/TO_NAVI”或“双地图”当成确定根因。

---

## 5. 边界

- 本轮**没有修改导航启动逻辑**，只增加日志/心跳/导出。
- 没有宣称导航已修复；2.3.9 的导航行为与 2.3.8 相同（除日志）。
- 不修改应用名称/图标/地图视觉。
- 车道仍等待百度工单，不标记已修复。
