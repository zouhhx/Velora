# Velora

**一个自己折腾着玩的极简 Android 巡航仪表——专门给平时喜欢开快车、又不想被路边突然冒出来的测速摄像头偷拍的司机准备的。**

平时开车不爱开着吵闹的地图导航一直指路，但又想知道这条路到底限速多少、前面有没有电子眼、区间平均跑超了没有、路口红绿灯还有几秒——Velora 就是为了这个随手攒出来的。顺手也接了**完整的百度地图搜索和路线导航**，真要找路也能直接开着走。

它里面的**当前道路限速、前方测速提醒、区间测速和红绿灯倒计时，全部靠百度地图开放平台提供真实数据**；有真数据就干净地亮出来提醒你，没信号或者服务没开的时候就安安静静不显示，绝不瞎猜乱报。

Android 8.0+ · arm64-v8a · v2.9.4

[在线体验网页演示](https://zouhhx.github.io/Velora/) · [直接下 APK 玩玩](https://github.com/zouhhx/Velora/releases) · [顺手写的文档](https://github.com/zouhhx/Velora/tree/main/project-docs)

<table>
  <tr>
    <td align="center">
      <a href="docs/images/cruise.png"><img src="docs/images/cruise.png" width="220" alt="巡航限速界面"></a><br>
      <sub>巡航限速</sub>
    </td>
    <td align="center">
      <a href="docs/images/camera.png"><img src="docs/images/camera.png" width="220" alt="前方电子眼，未超速"></a><br>
      <sub>前方电子眼（底部胶囊提醒）</sub>
    </td>
    <td align="center">
      <a href="docs/images/overspeed.png"><img src="docs/images/overspeed.png" width="220" alt="超速预警"></a><br>
      <sub>超速预警（&lt;10%）仅变红</sub>
    </td>
  </tr>
  <tr>
    <td align="center">
      <a href="docs/images/overspeed-severe.gif"><img src="docs/images/overspeed-severe.gif" width="220" alt="严重超速，速度与警示徽章红色闪烁"></a><br>
      <sub>超速预警（&gt;10%）红色闪烁</sub>
    </td>
    <td align="center">
      <a href="docs/images/traffic-light.png"><img src="docs/images/traffic-light.png" width="220" alt="路口红绿灯倒计时"></a><br>
      <sub>红绿灯状态和倒计时</sub>
    </td>
    <td align="center">
      <a href="docs/images/interval.png"><img src="docs/images/interval.png" width="220" alt="区间测速"></a><br>
      <sub>区间测速</sub>
    </td>
  </tr>
</table>

## 先在网页上试一下

懒得装 APK 的话，直接点开 **[在线交互演示](https://zouhhx.github.io/Velora/)** 就能看动态效果——左边是一段极简模拟路况，右边手机画面实时联动（正常巡航 → 路口绿灯 → 电子眼超速变红闪烁 → 区间测速）。也可以把 [`docs/index.html`](docs/index.html) 下到本地双击打开。

## 里面都有啥

- **极简巡航限速**：只留一个大车速环和当前道路限速，能自己调超速阈值；没数据就不乱显示。
- **电子眼 & 区间测速**：前方 800 米内弹出电子眼提醒，进区间后会算平均车速和剩多少米出区间。
- **路口红绿灯倒计时**：快到路口时底部弹出灯色和读秒。
- **地图与导航**：内置百度地图浏览、地点搜索、路线规划和后台/锁屏语音导航；**导航（能用，但被百度 SDK 坑得很惨，下面有真实吐槽）**。
- **0–100 km/h 加速测试**：藏在设置页里，纯靠本地 GPS 算成绩、记历史最佳；右上角带一个**加速度计辅助计算**开关（默认关闭），开启后用加速度计帮忙抓起步瞬间来补偿 GPS 延迟。

> **看界面猜信号的小技巧**：  
> - 只要手机连上网拿到大致位置，**主页右上角的小地图**就会出现；  
> - **只有走到室外、GPS 精度达标时，中央的速度计圆环才会显示**——如果速度计没出来，直接说明当前 GPS 信号差或者头顶有遮挡。

### 零百加速与辅助开关

入口在 **设置 → 性能测试 → 零百加速**。页面右上角的 **「加速度计辅助计算」** 默认关闭；开启后，加速度计只负责辅助判断起步瞬间，最终成绩仍以 GPS 速度和时间戳为准，不会拿传感器数值硬凑成绩。

## 怎么用

### 设置页在哪？（第一次用必看）

主界面为了干净没放设置按钮：

1. 点一下巡航主页**右上角的小地图区域**，会切到完整地图页；
2. 完整地图页**右上角就有设置（⚙）按钮**；
3. 进去点 **数据服务与密钥**，就能填自己的 AK / TTS Key，或者一键复制包名和签名 SHA-1。

> **小提示**：如果你是自己拉源码编译且还没填 `baidu.map.ak`，主页右上角小地图会是空白的——**别慌，直接点那块空白区域一样能进地图页找到设置**。

### 方式一：直接装 APK（推荐）

去 [Releases](https://github.com/zouhhx/Velora/releases) 下最新的公开安装包就行。公开包里已经内置了我的基础地图 AK，**装上就能直接看地图、导航、用 GPS 车速表和测零百**。

> 公开包目前是 debug 签名，自己长期用或上架的话，记得换成自己的 release 签名，并重新绑定地图 AK。

### 方式二：自己拉源码编译

需要 Windows PowerShell、JDK 17、Android SDK 36。

```powershell
git clone https://github.com/zouhhx/Velora.git
cd Velora
Copy-Item local.properties.example local.properties

# 填入你自己的 baidu.map.ak；可选填 horizon.ak / mimo.api.key
.\test.ps1
.\gradlew.bat assembleDebug
```

构建产物在 `app/build/outputs/apk/debug/app-debug.apk`。`local.properties` 已被 `.gitignore` 排除，别把它和 AK 一起提交上去。

## 更多实机图与折腾笔记

### 导航功能实机截图 & 真实吐槽

导航能用，但体验确实一般。这里有一些不是“我代码没写好”，而是被百度 SDK 9.0.2 底层架构坑惨了的硬边界：

- **退出导航后地图回不到原样了**：
  不是我们不切，是百度底层的 Native 地图引擎是**全局共享**的。导航用完，底图虽然没了路线，但整个地图场景卡在了“导航模式”（没有 POI，单指拖不动）。
  我们试过各种官方 API 让它复位（返回成功但视觉不生效），试过暴力重建地图（直接白屏），最后甚至搞了个**独立 Activity** 想把导航隔离出来，结果发现底层用的还是同一个引擎，不仅地图卡死在“北京”出不来，退出后主屏还被污染得更乱了。这条路线已经判死，别再来一次。
  *解决办法*：如果你退出来发现地图拖不动了，别慌，**直接杀后台重启 App** 就能恢复。

- **导航中只能双指缩放，单指拖不动**：
  因为导航引擎霸占了相机控制权，这也是硬伤，换独立页面也救不回来。

- **备选路线气泡关不掉 / 原生红绿灯没数据**：
  想关掉那堆气泡？百度底层的 `.so` 文件根本没实现那个 JNI 接口，一调直接 `UnsatisfiedLinkError`，搞不好就闪退。至于红绿灯，更是数据都不给，只能干瞪眼。

- **导航默认比例尺偏大**：
  进去之后默认太大，看不到车道级细节，需要你手动双指放大一下。

> 这些底层架构的详细排查记录，放在 [`project-docs/EXP_NAV_ACTIVITY.md`](project-docs/EXP_NAV_ACTIVITY.md) 里了，算是给后来人避坑了。

<table>
  <tr>
    <td align="center"><a href="docs/images/map-browse.jpg"><img src="docs/images/map-browse.jpg" width="220" alt="完整地图页"></a><br><sub>完整地图页</sub></td>
    <td align="center"><a href="docs/images/nav-search.jpg"><img src="docs/images/nav-search.jpg" width="220" alt="搜索目的地"></a><br><sub>搜索目的地</sub></td>
    <td align="center"><a href="docs/images/nav-route.jpg"><img src="docs/images/nav-route.jpg" width="220" alt="路线方案"></a><br><sub>路线方案</sub></td>
  </tr>
  <tr>
    <td align="center"><a href="docs/images/nav-3d.jpg"><img src="docs/images/nav-3d.jpg" width="220" alt="3D 导航"></a><br><sub>3D 导航</sub></td>
    <td align="center"><a href="docs/images/settings-home.jpg"><img src="docs/images/settings-home.jpg" width="220" alt="设置首页"></a><br><sub>设置首页</sub></td>
    <td align="center"><a href="docs/images/zero100.jpg"><img src="docs/images/zero100.jpg" width="220" alt="零百加速"></a><br><sub>零百加速</sub></td>
  </tr>
</table>

### 为什么用百度 + 两套 AK 手把手申请

#### 为什么用百度？高级服务过期了会怎样？

很多人肯定会想：“高德、腾讯不行吗？”——我早就调研过了，那两家公开开放平台给的巡航限速和红绿灯数据还不如百度多，更实现不了。

Velora 的核心巡航能力依赖百度地图开放平台的两个高级服务：

- 当前道路限速 & 电子眼：依赖百度的 **超视距巡航(websocket长连接)**；
- 路口红绿灯倒计时：依赖百度的 **红绿灯服务**。

这两项都不是永久免费的，需要单独提交工单申请，而且一般只给半个月（15 天）试用期。一旦试用期过了，这软件最核心的限速、电子眼和红绿灯提示就相当于“残废”了，只剩基础地图、导航、GPS 车速表和零百加速能用。

#### 手把手自己申请两套 AK

**1）服务端 AK（管超视距限速、电子眼、红绿灯）**

1. 点「创建应用」，应用类型选 **服务端**；
2. 往下拉找到 **高级服务**，找到 **超视距巡航(websocket长连接)** 和 **红绿灯服务**；
3. 点开提交工单申请（说明个人测试用途，基本都会给过，但只有半个月试用期）。

**2）Android 应用端 AK（管地图显示、搜索、导航）**

1. 再点一次「创建应用」，应用类型选 **Android应用**；
2. 如果你自己改代码重签编译：PackageName 和 SHA-1 填你自己的（App 设置页可以直接一键复制）；
3. 如果你直接装我 Releases 里的公开 APK：PackageName 填 `com.zouhu.speedlimit`，开发版/发布版 SHA-1 填：

```text
BB:27:23:23:0A:06:55:5D:F9:51:2F:D4:F2:FE:07:26:CC:9F:D1:5E
```

拿到 AK 后填进 App 的 **设置 → 数据服务与密钥**（如需导航语音播报，顺手再填个小米 `mimo.api.key`）。

#### 百度控制台截图（5 张）

<table>
  <tr>
    <td align="center"><a href="docs/images/baidu-console-server-app.png"><img src="docs/images/baidu-console-server-app.png" width="330" alt="百度控制台：创建服务端应用"></a><br><sub>创建服务端应用</sub></td>
    <td align="center"><a href="docs/images/baidu-console-advanced-websocket.png"><img src="docs/images/baidu-console-advanced-websocket.png" width="330" alt="百度控制台：高级服务与超视距巡航"></a><br><sub>高级服务 · 超视距巡航</sub></td>
  </tr>
  <tr>
    <td align="center"><a href="docs/images/baidu-console-traffic-light.png"><img src="docs/images/baidu-console-traffic-light.png" width="330" alt="百度控制台：红绿灯服务需联系申请"></a><br><sub>红绿灯服务 · 工单提示</sub></td>
    <td align="center"><a href="docs/images/baidu-console-android-app.png"><img src="docs/images/baidu-console-android-app.png" width="330" alt="百度控制台：创建 Android 应用"></a><br><sub>创建 Android 应用</sub></td>
  </tr>
  <tr>
    <td align="center" colspan="2"><a href="docs/images/baidu-console-android-sha1.png"><img src="docs/images/baidu-console-android-sha1.png" width="330" alt="百度控制台：填写包名与 SHA-1"></a><br><sub>填写 PackageName / SHA-1</sub></td>
  </tr>
</table>

## 用了什么写的

Kotlin 2.2 · Jetpack Compose (Material 3) · 百度地图导航 SDK 9.0.2 · OkHttp · EncryptedSharedPreferences

## 随便说说

纯个人兴趣折腾的小玩具，过程里攒的杂七杂八文档都放在 [文档目录](https://github.com/zouhhx/Velora/tree/main/project-docs) 里。觉得好玩欢迎提 Issue / PR；反馈问题时记得附上手机型号和复现步骤，注意别把自己的真实住址或 AK 截图传上来。

> 地图、导航、限速、电子眼与红绿灯数据均由百度地图开放平台提供，请遵守对应服务条款。安全驾驶，别真拿命开快车。
