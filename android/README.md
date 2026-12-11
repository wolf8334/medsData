# 家庭用药 Android 客户端

这是 `medsData` B/S 药品管理系统的独立原生客户端。Android 工程仅复用后端 `/api` 接口，不修改 Web 或后端业务代码。Kotlin + Jetpack Compose + Material 3 实现五个页面：今日、历史、库存、方案、管理。

## 环境与版本

| 项目 | 本机结果 |
| --- | --- |
| 系统与仓库 | Windows；仓库根目录 `C:\Users\Administrator\IdeaProjects\medsData` |
| JDK | 项目本地 `android/.toolchain/jdk-17.0.21.1+2`；系统 Java 8/26 配置未改变 |
| Android SDK | `D:\Android\Sdk`；当前用户 `ANDROID_HOME` 指向此处 |
| Platform | API 37.2 原有、37.0 已安装；`compileSdk=37.2`、`targetSdk=37` |
| Build-Tools | 36.0.0、37.0.0；AGP 默认使用 36.0.0 |
| Command-line / Platform-Tools | 22.0 / 37.0.3；不需要 Android Studio、模拟器、NDK 或 CMake |
| Gradle / AGP | Wrapper 9.6.1 / Android Gradle Plugin 9.4.0 |
| Kotlin / Compose | Kotlin 与 Compose Compiler 2.2.10；Compose BOM 2026.12.00，Material 3 由 BOM 管理 |

本阶段复用已有 SDK、JDK 压缩包解压结果、Wrapper 和 Gradle 缓存；未新增 Android 开发工具。首次业务构建只下载了所需的 Android/Compose 依赖。Release 开启 R8 代码优化与资源压缩。

## 页面与后端接口

| 页面 | 原 B/S 功能 | 复用接口 |
| --- | --- | --- |
| 今日 | 按日期显示所有启用用药人的早晚方案、记录服药、改时间、撤销 | `/api/home`、`/api/take-records` |
| 历史 | 月历完成状态、按日查询、编辑/撤销/删除记录 | `/api/calendar`、`/api/take-records`、`/api/persons` |
| 库存 | 按人及药品估算可维持天数、库存与低库存提示、包装换算、入库/减少/盘点、流水筛选 | `/api/stocks/coverage`、`/api/stocks`、`/api/stocks/change`、`/api/stocks/logs` |
| 方案 | 按人查看当前/待生效/历史方案，新建、创建新版本、编辑待生效方案、删除 | `/api/plans`、`/api/drugs`、`/api/persons` |
| 管理 | 用药人和药品的新增、编辑、启用/停用 | `/api/persons`、`/api/drugs` |

服药去重、方案生效区间、库存扣减与回补、单位一致性校验、库存不足校验等由原后端执行；客户端显示后端业务错误。所有列表包含加载、空数据与失败提示；操作成功或失败有界面反馈。

## 开发环境地址与门禁

- `config/dev.properties`：构建时写入 dev 地址。本机当前为 `http://192.168.4.201:8088/`。局域网 IP 变更时修改此文件并重建，也可在 dev 应用的“配置”页面修改地址。
- `config/prod.properties`：生产地址占位为 `https://example.invalid/`，仅用于提示尚未配置；正式版可在应用内填写实际 HTTP 或 HTTPS 地址。
- 本地忽略 Git 的 `config/dev.local.properties` 可设 `gateEntry=...`，构建时写入 dev 包。客户端首次收到门禁 404 时自动获取 Cookie 并重试；会话失效时同样处理。若本地没有此文件，可在“配置”页面输入入口路径。
- dev 包名为 `com.medsdata.android.dev`，与 prod 包分离，避免测试数据与正式数据混用。两个版本均支持 HTTP 和 HTTPS 服务地址。

手机需要与开发电脑处于可互访的局域网。本机测试期间有名为 `MedsData Android Dev 8088` 的 Windows 防火墙规则，仅放行 `192.168.4.0/24` 到 `192.168.4.201:8088` 的入站连接。测试结束后可在管理员 PowerShell 执行 `Remove-NetFirewallRule -DisplayName 'MedsData Android Dev 8088'`。如果电脑局域网 IP 改变，须同步更新 dev 地址和规则。

**Android 17 局域网权限：**dev 和 prod 包首次启动会请求“本地网络/附近设备”权限；连接局域网中的 HTTP 服务时请允许。若曾拒绝，可在应用内点“允许本地网络访问”，或到系统设置的“家庭用药”应用权限页开启。目标 API 37 的应用缺少此权限时，即使手机浏览器能打开后端，应用连接局域网仍可能超时。顶部栏已延伸到状态栏，并与页面使用同一背景色。修复记录见 [2026-12-11-Android17局域网权限与状态栏修复记录.md](docs/2026-12-11-Android17局域网权限与状态栏修复记录.md)。

应用启动图标使用兹白卡通头像的 Android 自适应图标，前景图位于 `app/src/main/res/drawable-nodpi/zibai_foreground.png`。当前正式包版本为 `1.0.2`；此前 dev 测试包为 `0.2.3-dev`。图标更新记录见 [2026-12-11-兹白卡通图标与联调包更新记录.md](docs/2026-12-11-兹白卡通图标与联调包更新记录.md)，服药时间、历史排序及状态栏修改见 [2026-12-11-服药时间历史排序与状态栏修复记录.md](docs/2026-12-11-服药时间历史排序与状态栏修复记录.md)。正式包初始化见 [2026-12-11-正式版签名与时间控件交付记录.md](docs/2026-12-11-正式版签名与时间控件交付记录.md)，库存可用天数见 [库存可用天数开发与验证记录](../docs/2026-12-11-库存可用天数开发与验证记录.md)。HTTP 修复见 [2026-12-11-正式版HTTP局域网支持修复记录.md](docs/2026-12-11-正式版HTTP局域网支持修复记录.md)。

## 构建与签名

在 `android/` 目录使用 PowerShell：

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-dev-release.ps1
```

输出：`C:\Users\Administrator\IdeaProjects\medsData\android\app\build\outputs\apk\dev\release\app-dev-release.apk`。此包使用本地测试密钥签名，可安装；测试密钥和口令存放在忽略 Git 的 `.signing/`，不能作为正式生产签名。`build-debug.ps1` 可构建开发调试包。

正式包首次启动时，在右上角“配置”中填写实际 HTTP 或 HTTPS 服务地址，必要时填写门禁入口路径。`config/prod.properties` 保留 `https://example.invalid/` 作为未配置默认值；它不对应真实服务器，不会自动连接正式数据。若希望预置正式地址，也可在构建前修改该文件。正式包使用忽略 Git 的 `.signing/prod-release.jks` 和 `.signing/prod-release.properties` 中的独立签名密钥；属性文件包含 `storePassword`、`keyAlias`、`keyPassword`。在 `android/` 目录执行：

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-prod-release.ps1
```

输出为 `app/build/outputs/apk/prod/release/app-prod-release.apk`。构建脚本会拒绝缺失的正式签名文件。**务必离线备份 `.signing/prod-release.jks` 和 `.signing/prod-release.properties`，并妥善保管**；遗失签名密钥后无法再以同一证书为已安装正式版提供更新。测试签名与正式签名、dev 包名与 prod 包名不同，因此两者可并存；正式版不读取 dev 包内的服务器配置。当前正式服务连接和真机业务验收待用户配置地址后完成。

## 本地测试后端

本次在 MySQL 中新建 `medsdata_android_test`，仅从现有 `medsdata` 复制表结构。已在测试库建立两名启用用药人（本人、孩子）的早晚方案及测试库存。现有库未写入。后端使用当前源码重新执行 Maven 打包后，以测试库覆盖参数在 `8088` 运行。

以后如需重启后端，先确保 MySQL80 服务运行，再于 `android/` 执行以下脚本；脚本交互输入数据库密码，不在文档、代码或命令行中保存口令：

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\run-dev-backend.ps1
```

## 目录

```text
android/
├─ app/src/main/java/com/medsdata/android/
│  ├─ Api.kt                 HTTP 与门禁 Cookie
│  ├─ Models.kt              API 数据模型
│  ├─ MainActivity.kt        主题、导航、服务配置
│  ├─ DayScreens.kt          今日与历史
│  ├─ StockScreen.kt         库存与流水
│  └─ PlansScreen.kt、ManageScreen.kt
├─ config/                   dev/prod 构建配置
├─ gradle/wrapper/           Gradle Wrapper
├─ build-dev-release.ps1     dev Release 构建
├─ build-prod-release.ps1    正式 Release 构建
└─ docs/                     开发记录
```

## 验证与待验收

已完成 devDebug 与 devRelease Gradle 构建、Release 签名校验、APK 包信息校验；本地后端测试库接口联调覆盖服药记录与库存回补、重复记录校验、记录编辑、月历、方案版本、药品/用药人维护、库存入库/减少/盘点与流水。实测证据见 [2026-12-11-原生业务开发与联调记录.md](docs/2026-12-11-原生业务开发与联调记录.md)。

此前 dev 版本已由用户在 Android 17 真机验收主要功能和显示。正式版使用日期、时间选择控件，且首次启动要求用户在“配置”中填写服务地址；用户配置前不会访问正式环境。`1.0.1` 新增库存可用天数，按今日生效方案的早晚用量合计估算每种药的完整天数，个人天数取最短值；`1.0.2` 恢复正式版 HTTP 局域网支持。正式服务连通性和新版真机显示仍待用户验收，不操作正式环境数据。
