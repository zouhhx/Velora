<div align="center">

# Velora

Android 巡航限速仪表，引入百度地图开放平台真实道路数据、拥有真实的测速拍照提醒，区间测速提醒，红绿灯状态及倒计时数据；优秀的地图导航功能，车道信息，简洁的语音以及mimo tts等其他功能。

`v3.0.0` · `Android 8.0+` · `arm64-v8a`

[在线演示](https://zouhhx.github.io/Velora/) · [下载 APK](https://github.com/zouhhx/Velora/releases) · [折腾笔记](https://github.com/zouhhx/Velora/tree/main/project-docs)

</div>

<br>

平时开车一直开着导航嫌太吵，只想看清当前道路限速、前方测速拍照在哪、区间均速、车道和红绿灯读秒；顺便引入了导航SDK，所以具备真正的可用导航能力。

### 巡航

<table>
  <tr>
    <td align="center" width="33%"><a href="docs/images/cruise.png"><img src="docs/images/cruise.png" width="230" alt="巡航限速"></a><br><sub>无测速不打扰</sub></td>
    <td align="center" width="33%"><a href="docs/images/traffic-light.png"><img src="docs/images/traffic-light.png" width="230" alt="车道与红绿灯"></a><br><sub>车道与红绿灯</sub></td>
    <td align="center" width="33%"><a href="docs/images/camera.png"><img src="docs/images/camera.png" width="230" alt="测速低于10%变红"></a><br><sub>测速 &lt;10% 变红</sub></td>
  </tr>
  <tr>
    <td align="center"><a href="docs/images/overspeed-severe.gif"><img src="docs/images/overspeed-severe.gif" width="230" alt="测速高于10%红闪"></a><br><sub>测速 &gt;10% 变红＋闪烁</sub></td>
    <td align="center"><a href="docs/images/interval.png"><img src="docs/images/interval.png" width="230" alt="区间测速与均速"></a><br><sub>区间测速与均速</sub></td>
    <td align="center"><a href="docs/images/highway.png"><img src="docs/images/highway.png" width="230" alt="高速限速120"></a><br><sub>高速限速 120</sub></td>
  </tr>
</table>

### 地图、导航与零百

<table>
  <tr>
    <td align="center" width="33%"><a href="docs/images/map-browse.png"><img src="docs/images/map-browse.png" width="230" alt="地图页"></a><br><sub>展开地图页</sub></td>
    <td align="center" width="33%"><a href="docs/images/nav-search.png"><img src="docs/images/nav-search.png" width="230" alt="搜索与子入口"></a><br><sub>搜索与子入口</sub></td>
    <td align="center" width="33%"><a href="docs/images/nav-route.png"><img src="docs/images/nav-route.png" width="230" alt="路线预览"></a><br><sub>路线预览</sub></td>
  </tr>
  <tr>
    <td align="center"><a href="docs/images/nav-3d.png"><img src="docs/images/nav-3d.png" width="230" alt="3D 导航"></a><br><sub>3D 导航</sub></td>
    <td align="center"><a href="docs/images/nav-alert.png"><img src="docs/images/nav-alert.png" width="230" alt="导航区间均速与四边红光"></a><br><sub>区间均速 · 四边红光</sub></td>
    <td align="center"><a href="docs/images/zero100.png"><img src="docs/images/zero100.png" width="230" alt="零百加速"></a><br><sub>零百加速</sub></td>
  </tr>
</table>

## 做了些什么

- **巡航仪表**：270度圆环速度计；没测速拍照时超速不打扰，有测速按 `<10%` 变红、`>10%` 变红加闪烁；区间测速单独算均速，路口出车道与红绿灯读秒。
- **地图与导航**：点主页右上角微缩地图展开全屏地图页（设置按钮在地图页右上角），搜地点支持子入口芯片；导航顶部合并转弯、车道和测速提醒，严重超速四边红光，支持单指拖图＋回正、总览↔跟随切换、车速联动视角。
- **零百加速**：放在设置页里，纯 GPS 算 0–100 km/h，带加速度辅助计算起步功能。

## 备忘

- Releases 里的 `v3.0.0` 公开包已内置地图 AK、服务端超视距 AK 和 MiMo Key，直接装就能用。
- 百度的「超视距巡航」和「红绿灯服务」试用期只有 15 天，哪天过期了进 **地图页右上角设置 → 数据服务与密钥** 换个新服务端 AK 就行。
- 自己编的话拷贝 `local.properties.example` 为 `local.properties` 填好密钥，跑 `.\gradlew.bat assembleDebug`。
- 公开包包名 `com.zouhu.speedlimit`，签名 SHA-1：`BB:27:23:23:0A:06:55:5D:F9:51:2F:D4:F2:FE:07:26:CC:9F:D1:5E`。

<details>
<summary>百度控制台申请位置备忘（5 张图）</summary>
<br>
<table>
  <tr>
    <td align="center"><a href="docs/images/baidu-console-server-app.png"><img src="docs/images/baidu-console-server-app.png" width="330" alt="创建服务端应用"></a><br><sub>创建服务端应用</sub></td>
    <td align="center"><a href="docs/images/baidu-console-advanced-websocket.png"><img src="docs/images/baidu-console-advanced-websocket.png" width="330" alt="超视距巡航"></a><br><sub>超视距巡航</sub></td>
  </tr>
  <tr>
    <td align="center"><a href="docs/images/baidu-console-traffic-light.png"><img src="docs/images/baidu-console-traffic-light.png" width="330" alt="红绿灯服务"></a><br><sub>红绿灯服务</sub></td>
    <td align="center"><a href="docs/images/baidu-console-android-app.png"><img src="docs/images/baidu-console-android-app.png" width="330" alt="创建 Android 应用"></a><br><sub>Android 应用</sub></td>
  </tr>
  <tr>
    <td align="center" colspan="2"><a href="docs/images/baidu-console-android-sha1.png"><img src="docs/images/baidu-console-android-sha1.png" width="330" alt="PackageName 与 SHA-1"></a><br><sub>PackageName / SHA-1</sub></td>
  </tr>
</table>
</details>

---

<sub>Kotlin 2.2 · Jetpack Compose · Baidu Map/Nav SDK 9.0.2 · OkHttp · EncryptedSharedPreferences</sub>

写在结尾：做这个软件的原因是我喜欢开快车而且经常开车超速被拍，开着导航确实就有测速拍照提醒但是因为我不喜欢开着导航听它废话，所以想自己做一个只提醒超速的软件出来，在让gpt调研国内三家地图平台的开放平台之后发现百度给的权限能够满需我的需求，我这个想法是切实可行，所以开始做了这么个软件。做的过程蛮曲折的，最开始的主开发模型是ds和qwen4max，后来半成品的时候bug太多，ds根本修不好，就引入了kimi k3.1pro来view代码找漏洞，然后最后出个清单让ds对着修，但ds能力还是不够，还是有很多问题修不好。后来又开了Google的pro会员，可以用上了neon，让neon审了一遍代码之后很多问题彻底水落石出了，也成功修好了(御三家还是强啊)。另外ui花了挺多时间调的，因为我想要的就是极简和流畅的动画，所以会发现整个软件的整体ui设计极其克制，我发现ai做的ui都会加进去很多文字注释，好像都形成一种独特的风格了，现在看软件和web一眼就能感觉出这是不是ai写的。其实ai写是这个时代必要的了，给想法就能实现谁不喜欢呢。但就是因为门槛低了所以会出现很多粗制滥造的软件和web。廉价的ui，千篇一律的风格，或许在这个ai时代，看似ai把人与人距离和门槛拉近了，其实是把人越拉越远了，会用且能用好ai和用不好ai，这两种人群的差距会越来越大了。
