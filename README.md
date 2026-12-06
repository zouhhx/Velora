<div align="center">

# Velora

自己写着玩的 Android 巡航限速仪表，顺手接了百度地图搜索、导航和小米 MiMo 语音。

`v3.0.0` · `Android 8.0+` · `arm64-v8a`

[在线演示](https://zouhhx.github.io/Velora/) · [下载 APK](https://github.com/zouhhx/Velora/releases) · [折腾笔记](https://github.com/zouhhx/Velora/tree/main/project-docs)

</div>

<br>

平时开车懒得一直开着导航，只想看清当前限速、测速拍照、区间均速、车道和红绿灯读秒；真要认路的时候点右上角小地图就能直接搜地点开导航。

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

- **巡航仪表**：160 满表弧、限速牌沿弧移动；没测速拍照时超速不打扰，有测速按 `<10%` 变红、`>10%` 变红加闪烁；区间测速单独算均速，路口出车道与红绿灯读秒。
- **地图与导航**：点主页右上角微缩地图展开全屏地图页（设置按钮在地图页右上角），搜地点支持子入口芯片；导航顶部合并转弯、车道和测速提醒，严重超速四边红光，支持单指拖图＋回正、总览↔跟随切换、车速联动视角。
- **零百加速**：放在设置页里，纯 GPS 算 0–100 km/h，右上角带加速度计抓起步开关。
- **唯一没治好的小毛病**：导航里的备选路线气泡关不掉，百度 9.0.2 `.so` 底层缺 JNI 接口，一调就崩，干脆不管了。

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
