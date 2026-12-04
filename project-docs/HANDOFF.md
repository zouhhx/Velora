# HANDOFF.md — Velora 开发交接基线（post-v2.9.5）

> 版本号：`app/build.gradle` 仍为 **2.9.5 / versionCode 37**（发行 tag `v2.9.5` 指向 `d589dcd`）；当前 `main` 已推进至 **`9db33d5`**（2026-12-04，在 `v2.9.5` 之后累计 21 个提交，尚未打新版本 tag）。
> 产物：最新全量测试包 `D:/1/Velora-theme-night-nav-debug.apk`（SHA-256：`A1B0B4BBC720D2874C86006D02BD89503D5DA0701A6FFD40BCC9EFF3B9BCEDC2`）；公开发行包 `D:/1/Velora-v2.9.5-public.apk` 为 `v2.9.5` 历史产物；`dist/Velora-preview-debug.apk` 仍保留 2.9.4/36 历史封版（不覆盖）。
> 自动化：JVM **210 / 0 failures / 2 live skipped**；`lintDebug` **0 errors**；`assembleDebug` 通过；instrumentation 4/4（SM-S9210 历史记录）。
> `dist/` 按 `.gitignore` 不纳入 Git；`archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 保持只读不改；v2.9.2–v2.9.5 历史文档已冷归档至 `project-docs/archive/`。

---

## 1. 一句话现状

在 `v2.9.5`（`d589dcd`）基础上，本阶段按单主题分批完成了 **全量四模块 Bug 审计修复（6 批）**、**设置页简洁重构与独立原生 Activity 化**，以及 **百度 Map-Navi 9.0.2 日夜机制字节码排查 + 全局外观模式与导航夜间防眩目联动**。全部改动已合入 `main`（`9db33d5`），自动化测试 210 条全绿、Lint 0 错误，**尚待真机逐项实测验收**。

## 2. 当前事实快照

| 项 | 值 |
|---|---|
| 当前分支 / HEAD | `main` / **`9db33d5`**（2026-12-04） |
| 发行基线 tag | `v2.9.5`（`d589dcd`，2.9.5 / 37）；本阶段 21 个提交尚未打新 tag |
| 备份分支 | `backup/full-audit-20261203`（本机留存，未合入） |
| 最新测试 APK | `D:/1/Velora-theme-night-nav-debug.apk`（含 `local.properties` 凭据，**不外发**） |
| 最新 APK SHA-256 | `A1B0B4BBC720D2874C86006D02BD89503D5DA0701A6FFD40BCC9EFF3B9BCEDC2` |
| 阶段参考包 | `D:/1/Velora-settings-ui-debug.apk`（`c6b614b`，已传 Google Drive）、`D:/1/Velora-v2.9.5-public.apk`（公开包） |
| `dist/` 历史封版 | `dist/Velora-preview-debug.apk`（2.9.4/36，保持未覆盖） |
| 自动化验证 | JVM **210 / 0 failures / 2 live skipped**；`lintDebug` **0 errors** |
| instrumentation | 4/4（2.9.4 SM-S9210 历史记录；本阶段未重跑） |

## 3. 自 `v2.9.5` 以来核心改动总览（详见 POST §32–§35）

1. **README 完善与历史脱敏**（`3f18d96`..`7c0fa00`）：完善根目录 `README.md`，脱敏身份信息并记录 Git 历史重写。
2. **全量四模块 Bug 审计与 6 批修复**（`09d23d3`..`0b18a2c`）：
   - `09d23d3`：补齐 `glide:4.16.0` 修复 `BNGlide4` 导航闲置 2–3 分钟崩溃；修正退出导航恢复参数为 `0`（浏览态）并复位 `TextureMapView` 控制器；改用 `BNRouteGuider.setBrowseStatus` + `MapController.mapStatus` 保留 `yOffset` 修复单指拖动跳变；隐藏备选气泡、修复总览恢复及转向/车道/播报映射。
   - `287d06b` / `c33ea81`：解析 HTTP `api_cruise` `lane_info`、修复区间平均圆盘限速与中点退出/长度、清理残留 `cameraSpeedLimit`、补齐配额 302 分类。
   - `d62a4a2` / `2bf7921`：`NavTrace` 线程安全、`TtsPlayer` 防泄漏、搜索查询隔离、`NavHud` 状态标签；超视距/红绿灯/定位并发加固、`SecretStore` 损坏自愈与备份排除、`CruiseService` Android 14+ FGS、`MainActivity`/`AppGraph`/`BeepPlayer` 加固。
   - `0b18a2c`：修复 `AccelViewModel` 初始化顺序 NPE 及计时/存储；门控闲置闪烁动画、修复竖屏重叠/大字号裁切与设置页触摸穿透。
3. **设置页简洁化与原生 Activity 化**（`1e35c78`..`c6b614b`）：精简去掉冗余小字与注释，底部「关于」加入 GitHub 链接（`https://github.com/zouhhx/Velora`）；将设置页与数据服务页拆为独立 `SettingsActivity` / `DataServicesActivity`（`Theme.SpeedLimitMeter.Page`），消除 OpenGL 底图离屏合成引起的转场卡顿掉帧；缓存 `SettingsRepository.latest` 与异步缓存 `AppSigningInfo.sha1`。
4. **全局外观模式 + 百度导航夜间防眩目**（`9db33d5`）：
   - 字节码查明旧版导航夜间失效根因：`ADD_MAP=false` 下必须直接对自建 `TextureMapView` 调 `BaiduMap.setMapThemeMode(BMThemeMode.MapThemeModeDark/Default)`（主题 ID `21`/`1`）+ `MapController.switchDayOrDarkTheme`，并在 `setMapType(MAP_TYPE_NORMAL)` 之后重新应用；导航侧须走官方 `getProfessionalNaviSettingManager().setDayNightMode(AUTO=1 / DAY=2 / NIGHT=3, 0)` + `BNMapController.setNightMode`。
   - 落地 `ThemePolicy`（+6 条单测）：设置页改为全局「外观模式」（跟随系统 / 浅色模式 / 深色模式）；深色模式全天锁暗；浅色模式及浅色系统进入导航时自动开启夜间防眩目（SDK `onDayNightChanged` 优先、`18:00–06:00` 兜底），退出导航即恢复浅色；`MainActivity`/`SettingsActivity`/`DataServicesActivity`/`AccelActivity`/`Theme.kt`/`NavSearchScreen` 全部完成深色适配。

## 4. 下一会话待办与真机实测清单（TODO）

> **原则：以下各项目前均为“代码 + 单测通过，待真机验证”，未拿到真机实测结果前不得标记为已验证。**

1. **主题与导航夜间防眩目实测（优先级 P0）**：
   - 切换 `深色模式` / `浅色模式` / `跟随系统` 立即生效，杀进程冷启动自动恢复；核对主页、设置、数据服务、零百加速、搜索页、弹窗在深色模式下无白底或低对比度文字。
   - 白天切 `深色模式` 进导航：确认百度底图变为深色底板（不再白底），退出后巡航底图保持深色。
   - 夜间（或改系统时间至 18:00–06:00）在 `浅色模式` 下：软件与巡航地图保持浅色 → 进入导航自动变深色底图 + 深色 `NavHud` + 浅色状态栏图标 → 退出导航恢复浅色。
2. **设置页与原生转场实测（优先级 P0）**：
   - 地图 ↔ 设置 ↔ 数据服务 / 零百加速 / 诊断页转场流畅不掉帧、速度手感一致；返回设置页保持滚动位置；点击「关于 → GitHub」正常跳转 `https://github.com/zouhhx/Velora`。
3. **全量 Bug 修复真机复测（优先级 P1）**：
   - 退出导航后底图 POI 与单指拖动是否恢复（复核 `MAP-01`）；
   - 导航中单指拖动不再瞬间跳中且松手后自动回正、退出总览恢复正常、无备选气泡；
   - 导航闲置 >3 分钟确认不再因 `BNGlide4` 闪退；
   - 零百加速正常进入不闪退；室外实车路测按需顺路收集 `VA-C01`/`VA-G01`/`VA-L01` 道路日志与长时二次导航（`O02`）观察。
4. **发版收口（真机全部通过后再做）**：
   - 如真机验收通过，再决定是否升版本号（注意跳过 `2.10.0`）并构建脱敏公开包。

## 5. 关键技术边界与禁止事项

- **不要**重建/条件移除 `TextureMapView`（拆 GL 上下文会导致持续白屏）。
- **不要**在 `setMapType(MAP_TYPE_NORMAL)` 后忘记重新调用 `MapSceneController.applyMapTheme`（`BaseMapInner` 会内部重置主题为 `1` 白天）。
- **不要**用 `awaitPointerEvent(PointerEventPass.Final)` 在父容器消费事件防穿透（会破坏子控件点击/滚动；应使用 `.pointerInput(Unit) {}` 或独立 Activity）。
- **不要**重新接入 `setIsOnlyDisplayMainRoute`（`carnavi:9.0.2` 缺 JNI）。
- **不要**移除 `io.reactivex:rxjava:1.3.8` 或 `com.github.bumptech.glide:glide:4.16.0`（两者均为百度导航运行时防闪退必需依赖，由 `NaviSdkDependencyTest` 守护）。
- **不要**把调试包（含 `HORIZON_AK`/`MIMO_API_KEY`）外发；**不要**修改 `applicationId`/`namespace`/签名；**不要**运行 `build.ps1` 覆盖 `dist/Velora-preview-debug.apk`；**不要**修改只读文件 `archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`；**不要**跑在线百度 API 测试。

## 6. 关键代码入口

- 主题策略与主题：`ui/theme/ThemePolicy.kt`、`ui/theme/Theme.kt`、`ui/theme/Color.kt`
- 设置与原生子页：`ui/screen/SettingsActivity.kt`、`ui/screen/SettingsScreen.kt`、`data/settings/SettingsRepository.kt`、`data/settings/SecretStore.kt`
- 导航与地图场景：`data/nav/BaiduNavSource.kt`、`data/nav/MapSceneController.kt`、`ui/screen/MapScreen.kt`、`ui/screen/CruiseScreen.kt`
- 诊断日志：`diag/nav-trace.log`、`diag/camera-trace.jsonl`、`diag/horizon-diag.log`（设置 → 诊断 → 导航诊断与日志）
