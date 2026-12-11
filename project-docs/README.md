# Velora 项目文档

> 本目录是 **Velora 项目的长期知识库（当前发行版本 v3.1.1 / versionCode 40，tag `v3.1.1`）**，面向后续开发者、模型和 Harness。
> 最后核对时间：**2026-12-11**（同步 v3.1.1 提示/警示彻底划清、巡航全屏四边红光闪烁、移除超速提示音与公开 Release 产物；2026-12-07 已完成文档大瘦身与冷热归档，主目录仅保留现行内容）。
> 依据：当前工作区代码 + `git log/status` + 冷归档历史文档。
> 原则：**代码是实现的最终依据；开发日志和旧文档只作线索。改过代码 ≠ 已验证；工作区有代码 ≠ 已进入主线。**

---

## 0. UI 演示与截图

- **在线产品短片**：[`../docs/index.html`](../docs/index.html)（Apple 风格网页产品短片，GitHub Pages 主入口）；旧交互式 UI 演示已归档至 [`../docs/interactive.html`](../docs/interactive.html)。
- **百度 AK 申请图解**：[`../docs/BAIDU_AK_GUIDE.md`](../docs/BAIDU_AK_GUIDE.md)。
- **GitHub Pages**：仓库 Settings → Pages → Source 选 `main` 分支的 `/docs` 目录。
- **截图**：`../docs/images/`（v3.0.0 统一浅色产品演示图 12 张 + 百度控制台参考图 5 张）。
- 演示页与截图**不得**包含真实车牌、住址、账号或密钥。

## 1. 项目是什么

Velora（包名 `com.zouhu.speedlimit`）是一个独立 Android GPS 限速巡航/测速 App，核心是：

- 当前道路限速；前方测速电子眼、区间测速；前方路口红绿灯（多方向灯态 + 倒计时）；
- 车道提示（巡航车道受百度车信授权限制；导航态有 SDK drawable 车道）；
- 地图与导航（百度地图/导航 SDK，非自研地图）。

产品视觉强调极简克制、同心圆角与高不透明悬浮材质（`slmFloatingCard`：`0.5dp` 细描边 + `alpha ≤ 10%` 环境阴影），支持全局外观模式（跟随系统 / 浅色模式 / 深色模式）与导航夜间防眩目联动。具体行为见 `PRODUCT_REQUIREMENTS.md`，设计规范见 `DESIGN_SYSTEM.md`。

## 2. 当前版本与状态

| 项 | 值 |
|---|---|
| 当前版本 | **3.1.1 / versionCode 40**（`2.10.0` 已跳过）；发行 tag `v3.1.1`，GitHub Release 已上线 |
| 历史发行 tag | `v3.1.0`（`4e2e071`，3.1.0 / 39）；`v3.0.0`（`069c57f`，3.0.0 / 38）；`v2.9.5`（`d589dcd`）；`v2.9.4` / `v2.9.3` / `v2.9.2` 保留；2.9.2 代码基线 commit `bbdc2a6` |
| 远端 | `origin` = `https://github.com/zouhhx/Velora.git` |
| 平台配置 | `compileSdk 36`、`minSdk 26`、`targetSdk 34`、`arm64-v8a` 单 ABI；`pageSizeCompat="enabled"` 兼容百度 4 KB 导航库 |
| 自动化基线 | JVM **332 / 330 passed / 0 failures / 2 live skipped**（按源码统计 `@Test`：`app/src/test` 324 + `app/src/testDebug` 8）；`assembleRelease`（含 `lintVitalRelease`）通过；instrumentation 仅 `NavStartWindowTest`（历史 4/4） |
| 公开发行包 | `Velora-v3.1.1-public.apk`（已上传 GitHub Release `v3.1.1` 存档，本地已清理，不纳入 Git；`124,403,427` bytes / 118.64 MiB，SHA-256 `5DA1AE65E72E4F2A872B0BE7C6E94D95C5523A37C1F995575EBCC43526F8F4C8`，`debuggable=false`，已按发版决策内置地图 AK + 服务端 `HORIZON_AK` + MiMo Key 以支持开箱即用，不含 `HORIZON_SK` 与任何 Debug/模拟页，签名 SHA-1 不变；Git 源码保持零密钥） |
| 调试包 | 按需经 `gradlew.bat assembleDebug` 本地构建（含 `local.properties` 凭据，**不外发**）；`dist/Velora-preview-debug.apk` 仍为 `b81fd2b` 产物未覆盖 |
| 工作区 | `main` 已同步 `origin/main`（`docs/` 下有本地未跟踪短片草稿，不推送）；本机保留备份分支 `backup/full-audit-20261203`、`exp/nav-activity`（已结项归档）；旧公开快照分支 `public-main` 已于 2026-12-09 删除 |
| 近期真机验收 | v3.1.1 巡航/导航电子眼限速独立标红与巡航全屏四边红光闪烁（2026-12-10 真机经 Debug 双演示页验收通过，已移除超速提示音及开关）；v3.1.0 零百极简界面、自动待命流程、本地 MiMo 离线 60/100 语音试听（默认冰糖）与历史单删二次确认（2026-12-10 真机经 Debug 桌面模拟面板验收通过，设置页去小字同步完成）；B19 冷启动首次展开小地图流畅度（`00f59f7`，真机冷启动实测通过）；B18 加固（`6ccbf0c`，室内冒烟通过）；导航态与主页 UI/动效/交互（`a19f41f`，经 Debug 双演示页真机复测通过）；零百历史/一键回正/路况开关/导航 HUD/总览相机/视角高度（`b81fd2b`）；搜索排序与终点圆点（`e2106a9`）；设置页跟手度（`a4f4f9f`） |
| **待真实道路路测** | 巡航/导航基于电子眼/区间自身限速的实车标红与纯 HTTP 降级；零百实车 0–100 精度、100 km/h 听语音松油门/电车动能回收与 `12 km/h` 终点容差匹配、实车振动下加速度计误触率与车载蓝牙闲置唤醒播报；导航态 HTTP 巡航电子眼 / 区间测速 / `PassedCameraTracker` 过点淘汰、码值 `53` 过滤、丢星恢复重查；其余见 `BUG_TRACKER.md` §3 |

> 读文档先记住：**当前发行版本是 `v3.1.1`（versionCode 40）。** 任何“已验证”必须区分「真机演示/模拟/室内冒烟」与「真实道路路测」。

### 2.1 历史沿革（冷归档）

- 2.9.2 真机结论与“冻结修补、只做报告”阶段 → `archive/BUG_TRACKER_2.9.2_TO_2.9.5.md`、`archive/DECISIONS_2.9.2_TO_2.9.5.md` §9（该冻结期已被 B1–B19 与 v3.0.0 发版推翻）。
- 2.9.3/2.9.4 SDK 边界与封版记录 → `archive/MAP_RESTORE_ACCEPTANCE.md`、`archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md`。
- 开源加固与 Git 历史重写（2026-12-01 `git filter-repo` 全 refs）→ `archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md` §19。
- 完整历史索引见 `IMPLEMENTATION_STATUS.md` §3。

## 3. 技术栈

- Kotlin 2.2.20；Jetpack Compose（**BOM `2025.12.00`**，Compose 1.10 / Material3 1.4）；AGP 8.13.2。
- Android：`compileSdk 36`、`minSdk 26`、`targetSdk 34`；`arm64-v8a` 单 ABI；debug/release 均 `minifyEnabled false`。
- 地图/导航：`com.baidu.lbsyun:BaiduMapSDK_Map-Navi:9.0.2`（自带地图 SDK，**不要**再单独加 `BaiduMapSDK_Map`）；搜索 `com.baidu.lbsyun:BaiduMapSDK_Search:9.0.0`。
- 导航防闪退必需依赖：`io.reactivex:rxjava:1.3.8` 与 `com.github.bumptech.glide:glide:4.16.0`（由 `NaviSdkDependencyTest` 守护，**不得移除**）。
- 网络 OkHttp 4.12；JSON kotlinx.serialization；设置 DataStore Preferences + EncryptedSharedPreferences；音频 `MediaPlayer` + 小米 MiMo TTS（直连，无网关）。
- 构建：Gradle wrapper；`build.ps1` / `test.ps1`（PowerShell，内部调用 `gradlew.bat`）。
- 后端：`backend/` 仅为已废弃历史资产（`DEPRECATED.md`），**当前 App 直连百度，不走网关**。

## 4. 开发环境与本地密钥

- Windows + PowerShell；JDK 17；Android SDK（compileSdk 36 / build-tools 36）；一台 `arm64-v8a` 真机（当前测试机：三星 SM-S9210 / Android 16）。
- 不需要 Android Studio；有 Gradle wrapper 即可。

`local.properties`（**gitignored，禁止提交/分发**）模板见 `local.properties.example`：

```properties
baidu.map.ak=...      # Android 应用端 AK：地图/导航/检索，绑定包名 + SHA1
horizon.ak=...        # 服务端 AK：超视距 WebSocket + HTTP 巡航 + 红绿灯
horizon.sk=...        # 可选服务端 SK；当前百度接口以 AK 鉴权
mimo.api.key=...      # 小米 MiMo TTS
```

- `app/build.gradle` 把 `baidu.map.ak` 注入 Manifest 占位符与 `BuildConfig.BAIDU_MAP_AK`，`horizon.ak/sk` 注入 `HORIZON_AK/SK`，`mimo.api.key` 注入 `MIMO_API_KEY`。
- **两套 AK 不通用**：地图 AK（Android 应用端，绑定包名 + SHA-1）不能代替服务端 AK；超视距/红绿灯属百度高级服务，需控制台工单单独开通。未开通或到期时按“无有效数据”隐藏，**不崩溃、不伪造**。
- 运行时凭据存 `EncryptedSharedPreferences`（设置 → 数据服务可输入/修改/重置，列表脱敏显示）；服务端 AK 保存后立即重建 Provider 并重连，MiMo Key 下次播报生效，地图 AK 需重启 App。
- 地图 AK 为空且无本机值 → `BaiduMapSdk.available=false` → 走静态图/占位降级（`MapBackdrop` / `MapImageCache`）。
- 开源构建默认不含任何真实密钥；`dist/`、`*.apk`、`*.jks`、`*.keystore`、日志/JSONL 均已 gitignored。

## 5. 构建与运行

```powershell
.\test.ps1     # 单测（testDebugUnitTest）
.\build.ps1    # 构建 debug APK 并复制到 dist/Velora-preview-debug.apk
```

- **开发验证构建请用 `gradlew.bat assembleDebug`**，避免 `build.ps1` 覆盖封版 `dist/Velora-preview-debug.apk`。
- 安装：`adb install -r <apk>`（本机有 adb 时）；路测可不连电脑。
- **包名固定 `com.zouhu.speedlimit`；不要改 `applicationId` 或签名**，否则百度 AK 失效。
- `app/build.gradle` **无 `signingConfigs`**：`assembleRelease` 产出未签名 APK，公开包签名是仓库外独立步骤（见 `OPEN_QUESTIONS.md` Q-31）。

## 6. 项目入口与目录

- 应用入口：`app/src/main/java/com/zouhu/speedlimit/ui/MainActivity.kt`（初始化百度地图 SDK、`NavTrace`、定位权限、前台巡航服务、全局 `appearanceMode` 主题与状态栏适配）。
- 主界面：`ui/screen/CruiseScreen.kt`（主页 ↔ 展开地图、搜索、导航 HUD 宿主与主题/夜间防眩目联动）；地图：`ui/screen/MapScreen.kt`。
- 设置与数据服务：`ui/screen/SettingsActivity.kt`（`SettingsActivity` + `DataServicesActivity`）+ `ui/screen/SettingsScreen.kt`。
- 导航：`data/nav/BaiduNavSource.kt` + `ui/nav/NavHud.kt` + `ui/nav/NavSearchScreen.kt`；数据：`provider/baidu/*`、`data/location/*`、`domain/*`。
- 设计系统：`ui/theme/*`、`ui/component/Slm*.kt`（规范见 `DESIGN_SYSTEM.md`）。
- Debug 专属（不进 release）：`app/src/debug/.../diag/`（`HorizonDiagActivity` / `NavDiagActivity` / `NavAlertDemoActivity` / `CruiseDemoActivity`）与 `app/src/debug/.../feature/accel/`（`AccelDebugSimulator` / `AccelDebugControls`，release 侧为 `app/src/release/` 空壳桩）。
- 关键历史文档：`docs/VELORA_MAP_SPEC_2.9.2.md`（2.9.2 地图开发日志，**与当前代码冲突处以代码为准**）；旧文档在 `docs/legacy/`。

## 7. 本目录文档职责（冷热分离）

### 主目录（v3.0.0 现行热文档，新会话直接全读）

| 文件 | 只负责 |
|---|---|
| `README.md` | 项目简介、版本状态、技术栈、环境、构建运行、目录、文档索引、证据等级 |
| `HANDOFF.md` | 交接基线、当前事实快照、待办与待验证清单、关键边界、关键代码入口 |
| `IMPLEMENTATION_STATUS.md` | v3.0.0 基线事实、v3.0.0 组成摘要、**历史归档索引**、v3.0.0+ 实施记录区 |
| `PRODUCT_REQUIREMENTS.md` | 产品定位、核心功能、预期行为、当前验收状态 |
| `ARCHITECTURE.md` | 真实架构、模块、依赖、数据流、关键实现、架构边界 |
| `DECISIONS_AND_BOUNDARIES.md` | 仍生效的技术/产品决策、边界、禁止事项（已与 v3.0.0 源码逐条对齐） |
| `BUG_TRACKER.md` | 现行已知限制、SDK/商务硬边界、待真机/真实道路验证项、文档与代码一致性复核 |
| `OPEN_QUESTIONS.md` | 仍未解决 / 待真实道路验证 / 待决策事项 + 已关闭问题极简索引 |
| `DESIGN_SYSTEM.md` | 现行设计 Token、同心圆角、弹簧动效、自绘组件、页面级硬约束、避坑教训 |
| `VA_C01_CAMERA_CAPTURE_FORMAT.md` | 道路实测采集格式（按需查阅） |

### `archive/`（已结项历史冷归档，按需按索引翻查）

| 文件 | 归档内容 |
|---|---|
| `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` | 2.9.2 原始全量技术审计总报告（**只读原件，禁止修改**） |
| `IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md` | v2.9.2 至 v2.9.5 封版前的实施详情（原 POST §3–§31） |
| `IMPLEMENTATION_STATUS_2.9.5_TO_3.0.0.md` | v2.9.5 → v3.0.0 累计实施明细（B9–B19、§32–§42，含批次总览表） |
| `UI_REFACTOR_PLAN.md` | UI 重构阶段 0–4 施工总纲与逐阶段交接日志（现行规范见 `DESIGN_SYSTEM.md`） |
| `BUG_TRACKER_2.9.2_TO_2.9.5.md` | 2.9.2 时代 Bug 正文、冻结期结论、编号历史 |
| `OPEN_QUESTIONS_2.9.2_TO_2.9.5.md` | Q-01～Q-28 全部历史问题（含已关闭项原始论证） |
| `DECISIONS_2.9.2_TO_2.9.5.md` | 已被推翻的历史阶段性决策（含 2.9.2 冻结期规则 §9） |
| `EXP_NAV_ACTIVITY.md` | 独立 NavActivity 实验失败结项归档 |
| `MAP_RESTORE_ACCEPTANCE.md` | 2.9.3/2.9.4 地图恢复专项验收记录 |
| `DEVELOPMENT_HISTORY.md` | 早期版本演进、失败尝试与历史经验 |

## 8. 证据等级（全文统一）

- **【代码确认】**：当前工作区源码直接可见，未依赖运行。
- **【单测确认】**：`testDebugUnitTest` 覆盖；当前 **332 tests / 330 passed / 0 failures / 2 live skipped**（3.1.0 为 320，3.0.0 为 308，2.9.5 为 193，2.9.4 封版时为 166）。**单测绿 ≠ 功能验收。**
- **【真机确认】**：有用户/真机反馈或日志；文档会注明版本/日期，并区分「真机演示/室内冒烟」与「真实道路路测」。
- **【未验证】**：代码存在，但没有真机/独立运行证据。
- **【阻塞】**：依赖百度授权/工单/外部条件。
- **【历史】**：旧版本/旧方案，不代表当前决策（统一在 `archive/`）。

## 9. 重要提醒

1. **不要把 2.9.2 开发日志当成“全部已实现”**：`docs/VELORA_MAP_SPEC_2.9.2.md` 至少有两处与当前代码不一致（导航地图红绿灯开关、备选路线开关、AK 读取位置），见 `OPEN_QUESTIONS.md` Q-03。
2. **不要把“代码能编译 / 单测绿”当成“功能已验证”**；未验证项见 `BUG_TRACKER.md` §3 与 `HANDOFF.md` §3。
3. **不要改包名/签名**：百度 AK 绑定 `com.zouhu.speedlimit` + SHA1。
4. **不要把调试 APK 外发**：`BuildConfig` 内含 `HORIZON_AK` / `MIMO_API_KEY`。
5. **不要修改只读原件** `archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`。
6. **不要在文档中写入真实密钥、签名密码或个人绝对路径**；产物路径统一用 `<工作区>/…` 或仅写文件名。
7. **开源历史已清理（2026-12-01）**：Git 历史已用 `git filter-repo` 重写（全部 refs/tags），密钥与身份信息已从历史移除；密钥轮换按用户决定暂缓。
