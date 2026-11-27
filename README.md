# Velora

> GPS 限速巡航与测速仪 · Android · `com.zouhu.speedlimit`
>
> 当前开源预览基于 **v2.9.4 (versionCode 36)**。地图/导航/检索使用百度地图 SDK；巡航数据可选接入百度服务端超视距与红绿灯服务。

Velora 把当前道路限速、前方测速电子眼、区间测速和多方向红绿灯放在同一块克制的驾驶界面上。所有数值只在有可信定位和真实数据时出现；无有效数据时不显示、不猜、不伪造。

## UI 演示与截图

- **[交互式 UI 演示（单文件、零依赖）](docs/index.html)**：左侧动态道路模拟，右侧 Velora 手机画面；支持 4 段剧本切换、暂停/开始与重播，左右状态同步。
- GitHub Pages：仓库 **Settings → Pages → Build from branch → `main` / `/docs`**，访问 `https://<your-user>.github.io/<repo>/` 即可打开演示。
- 真机截图展示位（待补充）：
  - `docs/images/cruise.png`：主页巡航态、限速圆牌与速度环
  - `docs/images/camera.png`：前方测速电子眼胶囊
  - `docs/images/traffic-light.png`：多方向盘红绿灯倒计时
  - `docs/images/interval.png`：区间测速平均圆盘

## 功能

- 当前道路限速与超速阈值（0/5/10/15/20%）。
- 前方 800m 测速电子眼胶囊；区间测速起终点、平均速度与剩余距离。
- 巡航红绿灯（static + dynamic 多方向灯态/倒计时）与导航 HUD 灯（独立链路）。
- 百度地图/导航/检索；导航语音支持后台/锁屏继续播报。
- 设置 → 性能测试 → 零百加速（0–100 km/h）：复用旧零百状态机与本地历史成绩；只读使用现有 GPS，不发起百度请求。
- 零百加速度计起步辅助为可选开关（默认关闭）：仅在 `AccelActivity` 前台准备/测试期间注册，辅助候选仍需 GNSS 速度确认，不参与成绩，也不把传感器值当作时间。
- 服务端 AK 未配置或高级服务到期时优雅降级：不影响基础 GPS 车速、地图浏览和导航。

## 设置与密钥

- 设置首页 → `数据服务与密钥`：二级页只显示服务端 AK、Android 应用端 AK、MiMo/TTS Key 三项配置，以及超视距/红绿灯/HTTP 三个服务状态。
- 服务端 SK 从界面隐藏；底层 `serverSk` 兼容字段保留，避免旧配置丢失。
- Android 应用端 AK 下显示当前包真实 `SHA-1` 与包名，支持一键复制，便于在百度控制台绑定签名。
- 所有密钥加密保存在本机并脱敏显示；`local.properties` 只作为编译期回退。

## 本地构建

环境：Windows PowerShell、JDK 17、Android SDK 36、`arm64-v8a` 真机。

```powershell
# 1. 配置本地密钥（不要提交）
Copy-Item local.properties.example local.properties
# 填入 baidu.map.ak / horizon.ak / mimo.api.key

# 2. 单测
.\test.ps1

# 3. 构建 debug APK（不会覆盖 dist/ 封版包）
.\gradlew.bat assembleDebug
```

- 构建产物：`app/build/outputs/apk/debug/app-debug.apk`。
- `build.ps1` 会额外把 APK 复制到 `dist/`；发布后请勿覆盖旧包。
- `local.properties`、`*.jks`、`*.keystore`、`dist/*.apk`、日志/JSONL 均被 `.gitignore` 排除。

## 两套 AK（不要混用）

| 配置 | 用途 | 申请/绑定 |
|---|---|---|
| `baidu.map.ak` / Android 应用端 AK | 地图、导航、搜索 | 百度控制台 Android 应用；绑定包名 `com.zouhu.speedlimit` + 签名 SHA-1 |
| `horizon.ak` / 服务端 AK | 超视距 WebSocket、HTTP 巡航、红绿灯 lamp | 服务端应用；HTTP 巡航可直接启用，**超视距/红绿灯属高级服务，需百度工单单独开通** |
| `horizon.sk` | 可选服务端 SK | 当前百度接口仅以 AK 鉴权；保留给未来签名流程 |
| `mimo.api.key` | 小米 MiMo TTS | 小米 MiMo 控制台 |

设置 → **数据服务与密钥** 可加密保存/修改并脱敏显示服务端 AK、Android 应用端 AK 和 MiMo Key；服务端 SK 在界面隐藏但兼容字段保留。服务端 AK 保存后立即重连，地图 AK 修改后需重启 App。未配置服务端 AK 时不会发起 Horizon/HTTP/lamp 请求。

## 公开发布

- 用于 GitHub Releases 的公开 APK 只内置 `baidu.map.ak`，保证地图、导航、检索、基础车速表与零百加速开箱可用。
- `horizon.ak`、`horizon.sk`、`mimo.api.key` 不进入公开包，由使用者自行在设置中填写。
- `local.properties`、签名证书、`dist/*.apk`、诊断日志和真实密钥均不进入公开仓库。

## 文档

- [项目文档索引](project-docs/README.md)
- [架构](project-docs/ARCHITECTURE.md)
- [产品需求](project-docs/PRODUCT_REQUIREMENTS.md)
- [已确定决策与边界](project-docs/DECISIONS_AND_BOUNDARIES.md)

## 已知边界

- 退出导航后百度 9.0.2 共享底图 POI/单指拖动不恢复（MAP-01）；不重建 `TextureMapView`。
- `setIsOnlyDisplayMainRoute` 在 `carnavi:9.0.2` 缺少 JNI，不再调用（MAP-04）。
- 巡航车道依赖百度车信商业授权，当前不显示；导航 drawable 车道是另一条链路。
- 16 KB 页大小仍受百度 `libapp_BaiduNaviApplib.so` 4 KB 对齐限制，保留 `pageSizeCompat`。

## 安全

本仓库不包含真实 AK/SK、MiMo Key、签名证书或日志。请不要把 `local.properties`、`backend/.env`、`dist/*.apk` 或诊断日志上传到公开仓库；如果曾在旧历史中提交过密钥，公开前必须轮换并清理历史。
