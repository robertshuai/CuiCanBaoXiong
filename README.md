<p align="center">
  <img src="docs/app-icon-512.png" width="112" height="112" alt="戴皇冠的宝熊抱着晶簇">
</p>

# 璀璨宝熊 · CuiCanBaoXiong

一款适合 2–6 人的宝石经营桌游。收集宝晶、购买产业、接待宝熊贵宾，争夺宝熊王国的冠冕。一个人可以和 AI 宝熊对局，朋友可以在同一 Wi-Fi 或手机热点下联机。也可以部署独立服务端，让 Android 和浏览器玩家坐在同一桌。

## 游戏截图

<table>
  <tr>
    <th>Android 首页</th>
    <th>对局界面</th>
    <th>规则图鉴</th>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home.png" width="230" alt="璀璨宝熊首页，含创建房间、加入房间和规则图鉴入口"></td>
    <td><img src="docs/screenshots/match.png" width="230" alt="对局界面，含对手信息、宝熊产业市场与宝晶操作区"></td>
    <td><img src="docs/screenshots/rules.png" width="230" alt="规则图鉴，介绍宝晶和二至六人资源配置"></td>
  </tr>
</table>

## 开一局

| 玩法 | 操作 |
| --- | --- |
| 单人陪玩 | 在 Android 首页创建房间，添加「见习熊 AI」或「熊大师 AI」，然后开始对局。 |
| 同网联机 | 所有手机连同一 Wi-Fi 或热点。房主创建房间，其他玩家扫房间二维码，或输入房主地址、房间号和加入码。无需公网或 Google Play 服务。 |
| Android 与 Web 跨端 | 启动独立服务端。在浏览器打开服务端首页，Android 玩家在「加入房间」中填相同的服务端地址。公开房可从大厅直接加入。 |

每回合可拿取宝晶、预留产业或购买产业。已购产业提供永久折扣，预留产业时可获得万能晶币「蜜珀金」。达到 15 声望分会触发末轮，所有玩家行动次数相同后结算。游戏包含三级共 90 张产业牌、10 位宝熊贵宾，并按人数调整宝晶库存与市场宽度。完整操作和特殊规则可在游戏内的「宝熊王国图鉴与规则」查看。

## Android 构建

需要 JDK 17 和 Android SDK 34。应用支持 Android 8.0（API 26）及以上。

```bash
./gradlew test
./gradlew :app:assembleRelease
```

签名后的 APK 输出到 `app/build/outputs/apk/release/CuiCanBaoXiong-<版本号>-release.apk`。当前版本为 **0.1.1**（`versionCode 2`）。Release 构建读取 Gradle 用户目录中 `cuicanbaoxiong-signing/release.p12` 和 `release.properties`，属性文件使用 `storePassword`。签名配置由各环境在本地提供。

每次发布新版本时，在 `gradle.properties` 中递增 `appVersionCode` 并更新 `appVersionName`。重复构建同一版本沿用原版本号。覆盖安装要求应用 ID 和签名一致，官方 Release 更新沿用同一签名。

## 启动独立服务端

使用 Kotlin/JVM 服务端时，先构建可执行 JAR，再启动服务。

```bash
./gradlew :server:fatJar
java -jar server/build/libs/server-all.jar --host 0.0.0.0 --port 8080
```

也可按 [Python 服务端说明](server-py/README.md) 使用 aiohttp 版本。浏览器打开 `http://<服务端IP>:8080/`，Android 端填写 `<服务端IP>:8080`。默认 HTTP 和 WebSocket 使用明文传输，适合可信局域网。对公网提供服务时，应通过支持 HTTPS 和 WSS 的反向代理接入。

## 项目结构

| 目录 | 职责 |
| --- | --- |
| [app](app/) | Kotlin、Jetpack Compose 和 Material 3 Android 客户端，包含相机扫码和本机建房入口。 |
| [game-core](game-core/) | 游戏规则、牌库、AI 策略、分玩家视图和规则测试。 |
| [lan](lan/) | Ktor WebSocket 房间服务、客户端、消息协议和断线恢复。 |
| [server](server/) | Kotlin/JVM 多房间服务端与 Web 客户端。 |
| [server-py](server-py/) | 基于 aiohttp 的 Python 服务端及其测试。 |

更多资料可查看 [联机协议](docs/protocol.md)、[手动测试](docs/manual-test.md)和[第三方依赖许可](THIRD_PARTY_LICENSES.md)。
