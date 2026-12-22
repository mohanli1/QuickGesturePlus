# 快捷手势+

**Android 8.0+ 的「轻敲 / 手势 → URL Scheme」快捷启动工具**（Miuix UI），纯本地、不联网。

把系统手势（小米 / Redmi HyperOS 的背部轻敲，或其他系统的快捷方式、手势映射、自动化触发）变成打开任意 URL Scheme 的快捷指令（默认 `likejz://ai-scan`）。不需要 Root 即可使用；可选 Root / Shizuku 保活无障碍。

> **来源与致谢**：本项目基于 [JiXiangKing80/XiaoMiBackTapHTTP](https://github.com/JiXiangKing80/XiaoMiBackTapHTTP)
> （MIT License，Copyright (c) 2026 JiXiangKing80）改造，沿用其「背部轻敲绑定静音 → 无障碍服务接收铃声广播」
> 的技术思路，将触发后的动作由发送 HTTP 请求改为打开 URL Scheme。原项目的版权声明与许可条款完整保留，
> 感谢原作者 JiXiangKing80 的开源工作。

## 下载安装

- 安装包见 [Releases](https://github.com/mohanli1/QuickGesturePlus/releases)，下载 `QuickGesturePlus-v3.3-release.apk`。
- **签名说明**：v3.3 起使用作者自有签名（不再使用公开测试密钥）。v3.2 及更早版本无法直接覆盖，需先卸载旧版再安装，旧版设置与日志会被清空。

### 校验签名

仓库根目录附有公钥证书 [`quickgesture-cert.pem`](quickgesture-cert.pem)（**不含私钥**）。下载 APK 后可核对签发证书：

```bash
apksigner verify --print-certs QuickGesturePlus-v3.3-release.apk
# 期望的证书 SHA-256（v3.3 起）：
# a511d458487825b9daa9185720ce8a9478fb2ec6dace61519e0f0aeb6ce2b23d
```

- 证书 DN：`CN=mohanli1, OU=QuickGesturePlus, O=mohanli1, L=Hangzhou, ST=Zhejiang, C=CN`
- 每个 Release 同时附 `SHA256SUMS.txt`，用于校验 APK 文件完整性。

## 支持范围

| 方式 | 适用设备 | 说明 |
|---|---|---|
| **方式 A：打开应用跳转** | **所有 Android 8.0+ 设备** | 只要能把某个手势 / 快捷方式 / 按键映射 / 桌面图标 / 自动化任务设为启动「快捷手势+」或打开 `hycustomjump://jump` 即可静默执行跳转。不显示界面，不需要无障碍、勿扰或保活 |
| **方式 B：静音触发** | **小米 / Redmi HyperOS 原生适配并实测；其他 Android 8.0+ 理论可用** | 无障碍监听系统标准 `RINGER_MODE_CHANGED_ACTION` 广播。任何能把触发动作变成「静音 / 振动」的系统或自动化方式都可触发；非 HyperOS 未充分测试，防误触过滤目前只覆盖 HyperOS 的系统 UI 组件 |

- **小米 / Redmi HyperOS**：在系统「背部轻敲」里，动作可选「打开应用」→ 用方式 A；只有「静音 / 振动 / 响铃」→ 用方式 B。两条链路都已原生适配。
- **其他品牌 / 原生 Android**：没有系统背部轻敲也能用——用系统快捷方式、手势 / 侧键映射、或 Tasker / MacroDroid 等自动化调用 `hycustomjump://jump`，走方式 A。要用方式 B，需要有办法把某个动作切到静音 / 振动（如自动化任务改铃声模式），并留意误触抑制包名只匹配 HyperOS 的界面组件。

## 与原项目的区别

| | XiaoMiBackTapHTTP（原项目） | 快捷手势+（本项目） |
|---|---|---|
| 触发后动作 | 发送自定义 HTTP 请求 | 打开任意 URL Scheme（默认 `likejz://ai-scan`） |
| 适用设备 | 小米 / Redmi 背部轻敲（静音） | Android 8.0+：方式 A 适用任意触发源；方式 B 监听静音广播（HyperOS 原生适配） |
| 网络权限 | 需要联网 | **不申请 `INTERNET` 权限，全程离线** |
| 界面 | 传统布局 | Miuix（HyperOS 风格）Compose UI，深浅色自适应 |
| 触发方式 | 固定 | 应用内切换「静音触发」/「打开应用跳转」 |
| 无障碍保活 | 无 | Root / Shizuku 守护脚本、开机自启、一键修复 |
| 外部调用 | 无 | `hycustomjump://jump` 静默跳转、`hycustomjump://open` 打开设置 |
| 其他 | — | 误触抑制、7 天诊断日志、多任务隐藏、矢量图标 |

## 原理

本应用不采集手势、不常驻传感器，只做两件事：接收「触发」并打开 URL Scheme。触发来源分两种：

- **方式 B（静音触发）**：把某个系统动作绑定为「静音」（HyperOS 上是背部轻敲）后，系统切换铃声模式并发出标准
  `RINGER_MODE_CHANGED_ACTION` 广播。本应用的无障碍服务监听该广播，识别到触发后还原触发前的铃声，
  再用 `Intent.VIEW` 打开你设置的 URL Scheme。任何 Android 设备只要能让某个动作切换铃声模式，都可走这条链路。
- **方式 A（打开应用跳转）**：触发源直接把「快捷手势+」作为目标（HyperOS 背部轻敲的「打开应用」、系统快捷方式、
  其他应用或自动化调用 `hycustomjump://jump`）。本应用的透明入口收到启动后直接静默执行 URL Scheme 并退出，
  不显示界面，也不依赖无障碍服务。

- 手势识别由系统或其他触发工具完成，本应用不读取传感器、不截图、不依赖 HTTP。
- 除方式 B 的铃声广播与误触过滤外，不读取任何无障碍事件（`canRetrieveWindowContent=false`）。
- 没有网络权限。

## 功能

- Miuix（HyperOS 风格）界面，自动适配深色模式。
- 自定义跳转目标：任意 URL Scheme，支持保存、测试、恢复默认。
- 轻敲监听开关（方式 B，也可在通知栏暂停/恢复）。
- 通知栏常驻通知只显示运行状态（监听中/已暂停/打开应用跳转），不显示跳转目标或 scheme。
- 兼容模式：轻敲后铃声变成「振动」也算触发（默认开启，适配部分 HyperOS 机型）。
- 后台保活：
  - Root：`su` 启动独立守护脚本 `/data/local/tmp/hy_custom_jump_guard.sh`，每 10 秒检查一次
    `enabled_accessibility_services` 与 `accessibility_enabled`，被系统清掉后自动写回。
  - Shizuku：以 shell（uid 2000）身份执行同一脚本 / 一次性修复，不需要 App 常驻。
  - 支持开机自动拉起守护（需自启动权限）。
- 一键修复无障碍、诊断日志（落盘保留 7 天，可复制）。
- 误触抑制（方式 B）：音量键 / 系统界面窗口出现时判定为手动静音，不触发跳转（默认开启；系统界面过滤目前覆盖 HyperOS 的 `com.android.systemui` / `com.miui.securitycenter` / `com.miui.powerkeeper`）。
- 触发方式可在应用内切换：
  - 「静音触发」：无障碍监听铃声广播，点桌面图标进入设置页；
  - 「打开应用跳转」：任一触发源（系统背部轻敲「打开应用」、快捷方式、其他应用调用 `hycustomjump://jump` 等）启动本应用都静默执行跳转，
    不显示界面；设置从通知栏或长按图标「打开设置」进入。
- 其他应用调用：`hycustomjump://jump` 静默跳转，`hycustomjump://open` 打开设置。
- 多任务界面隐藏：最近任务列表不显示本应用（「更多」页可开关）。
- 界面分为「概览 / 保活 / 更多」三个标签页；使用说明内置于「更多」页。

## 使用

先安装并打开「快捷手势+」，在「概览 → 跳转目标」填写 URL Scheme 并保存、测试。之后按你的触发来源二选一：

### 方式 A：打开应用跳转（通用，推荐）

适用于任何 Android 8.0+ 设备——只要能把某个手势、快捷方式或自动化任务指向「快捷手势+」：

1. 打开「快捷手势+」→「概览 → 触发方式」切到「打开应用跳转」。
2. 指定触发源，任选其一：
   - **小米 / Redmi HyperOS**：设置 → 更多设置 → 快捷手势 → 背部轻敲 → 轻敲两下 → 选择「打开应用」→ 选择「快捷手势+」。
   - **其他系统**：用系统快捷方式、手势 / 侧键映射、桌面图标，或自动化 App 的「打开应用」/「打开链接 `hycustomjump://jump`」指向「快捷手势+」。
3. 完成。触发后静默执行跳转并立即退出；此模式下桌面图标也会静默跳转，进入设置请点通知栏通知或长按图标 →「打开设置」。
   该方式不需要无障碍服务、勿扰权限或后台保活。

### 方式 B：静音触发（适用于只能把触发动作设为静音的机型 / 系统）

1. 打开「快捷手势+」→「概览 → 触发方式」切到「静音触发」。
2. 把触发动作设为「静音」（或「切换响铃、振动和静音」）：
   - **小米 / Redmi HyperOS**：设置 → 更多设置 → 快捷手势 → 背部轻敲 → 轻敲两下 → 选择「静音」。
   - **其他系统**：使用能把铃声切到静音 / 振动的系统快捷方式或自动化任务。
3. 开启无障碍服务（Android 13+ 若开关灰色，先到 应用信息 → 右上角 ⋮ → 允许受限设置）。
4. 授予「勿扰」权限（`setRingerMode` 还原铃声需要）。
5. 应用信息 → 权限管理 → 允许「后台弹出界面」，并打开自启动、省电设为无限制。
6. 若触发后铃声变成「振动」而非完全静音，保持「保活 → 兼容模式」开启（默认开启）。
7. 如无障碍仍被系统回收：在「保活」页授权 Shizuku 或授予 Root，打开「后台守护」。

## 构建

- JDK 17、Gradle 8.5、Android SDK Platform 34、Build-Tools 34.0.0
- Kotlin 2.0.21（Compose Compiler Plugin 同版本）、AGP 8.2.2
- 依赖：Miuix `top.yukonga.miuix.kmp:miuix-android:0.2.9`、Shizuku API/Provider 13.1.5

```bash
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

## 已知限制

- 包名保持 `com.backtap.httpfire`，可覆盖安装旧版。
- **支持范围与机型适用**：本应用不限于小米设备，但两条路径的适用范围不同：
  - **方式 A**：任意 Android 8.0+ 设备，只要有办法启动本应用或打开 `hycustomjump://jump`（HyperOS 背部轻敲「打开应用」、系统快捷方式、手势 / 侧键映射、桌面图标、自动化工具等），不需要系统自带背部轻敲；
  - **方式 B**：需要系统或其他工具能把某个动作切换为静音 / 振动并发出标准 `RINGER_MODE_CHANGED_ACTION` 广播。小米 / Redmi HyperOS 的背部轻敲（静音）已原生适配并实测；其他系统（原生 Android、其他品牌）理论可用，但**未充分测试**，且误触过滤的系统界面包名只覆盖 HyperOS（`com.android.systemui` / `com.miui.securitycenter` / `com.miui.powerkeeper`），在非 HyperOS 上从控制中心手动静音可能被误判为触发。
  - HyperOS 旧机型 / 旧版本若背部轻敲既没有「打开应用」也没有「静音」，可改用系统快捷方式或自动化指向本应用（方式 A）。
- **方式 B（静音触发）的固有限制**：手机本来处于静音时，轻敲会切回响铃而不触发；手动在控制中心点静音或用音量键切到振动
  会被当成一次触发，这是铃声广播方案无法区分来源导致的。方式 A 不经过铃声广播，不受此限制。
- 守护脚本位于 `/data/local/tmp/hy_custom_jump_guard.sh`，停止守护时会被结束并清理。
- 系统升级或重启后可能要求重新授权（无障碍、后台弹出界面、自启动等）。
- v3.3 起更换为自有签名：与 v3.2 及更早版本签名不同，无法覆盖安装，需先卸载旧版再装（会清空设置与日志）。

## 风险提示与规避

本应用会申请**无障碍服务**，并可选使用 **Root / Shizuku** 保活，请在使用前了解以下风险：

| 风险 | 说明 | 规避方式 |
|---|---|---|
| 无障碍权限敏感 | Android 的无障碍服务可读取界面内容。本应用已声明 `canRetrieveWindowContent=false`，只监听铃声模式广播和音量键事件，不读取窗口内容、不截屏 | 只从本仓库或可信来源安装；核对包名 `com.backtap.httpfire` 与签名；不使用时在系统设置关闭无障碍 |
| Root / Shizuku 守护 | 脚本以 Root 或 shell（uid 2000）身份每 10 秒检查一次 `accessibility_enabled` 与 `enabled_accessibility_services`，被系统清掉时写回本应用条目 | 脚本只维护本应用自己的条目、保留其他无障碍服务，源码见 `KeepAlive.kt` 可自行审阅；仅在无障碍被系统回收时开启，不用时在应用内「停止守护」；Root 权限建议只授予可信设备 |
| 外部应用触发 | 任何应用都可调用 `hycustomjump://jump`；在「打开应用跳转」模式下，桌面图标 / 轻敲也会立即执行跳转 | 只设置可信的 URL Scheme；不需要时可关闭监听开关（通知栏可暂停）；跳转目标请填官方应用的 scheme，避免打开来历不明的页面 |
| 误触发（仅方式 B） | 在控制中心手动点静音、或静音状态下调整音量，可能被识别为一次轻敲；系统界面过滤包名只覆盖 HyperOS，其他 ROM 上误触概率更高 | 保持「防误触」开启（音量键 1.2s、系统界面窗口 0.8s 内忽略），并保留 3 秒冷却；非 HyperOS 优先使用方式 A |
| 诊断日志 | 日志仅保存在本机 `filesDir/events.log`，保留 7 天、最多 3000 条，记录铃声模式变化与触发结果，不含窗口内容或输入内容 | 不联网、不上传；复制并分享日志前请自行检查其中是否含有敏感时间信息 |
| 签名密钥 | 仓库不包含任何签名密钥；`quickgesture.jks` 与 `keystore.properties` 仅在作者本地保存（已被 `.gitignore` 排除） | 自行构建请生成并备份自己的密钥（丢失将无法覆盖升级）；不要把 keystore 与密码提交到公开仓库；v3.3 起签名与旧版不同，升级需先卸载 |
| 开机自启与后台弹出界面 | 为保活与静默跳转使用的系统权限 | 如不需要可在「更多」中关闭相关开关与「多任务隐藏」 |

## 致谢与许可证

- 感谢 [JiXiangKing80/XiaoMiBackTapHTTP](https://github.com/JiXiangKing80/XiaoMiBackTapHTTP) 提供原始实现与「背部轻敲 + 无障碍广播」的技术思路。
- 感谢 [Miuix](https://github.com/miuix-kotlin/miuix) 提供 HyperOS 风格 Compose UI 组件、[Shizuku](https://github.com/RikkaApps/Shizuku) 提供 shell 权限调用方案。
- 本项目以 [MIT License](LICENSE) 发布，原项目版权声明与许可条款予以保留。

## 构建与签名

- 配置：Gradle 8.5 + JDK 17 + compileSdk 34。
- Release 签名使用仓库根目录下的 `quickgesture.jks`，凭据从 `keystore.properties` 读取；两者均被 `.gitignore` 排除，不随仓库分发。仓库提供 [`keystore.properties.example`](keystore.properties.example) 模板与公钥证书 [`quickgesture-cert.pem`](quickgesture-cert.pem) 供核验。
- 自行构建前先生成密钥并写 `keystore.properties`：

```bash
keytool -genkeypair -v -keystore quickgesture.jks -alias quickgesture \
  -keyalg RSA -keysize 2048 -validity 10950 \
  -dname "CN=your-name, OU=QuickGesturePlus, O=your-name, C=CN"

cat > keystore.properties <<EOF
storeFile=quickgesture.jks
storePassword=你的密码
keyAlias=quickgesture
keyPassword=你的密码
EOF
```

- 没有 `keystore.properties` 时 release 构建会产出未签名 APK。
- Release 包需再做一次 16 KB 页对齐并重签（AGP 8.2 不会自动做）：

```bash
gradle assembleRelease
zipalign -f -P 16 4 app/build/outputs/apk/release/app-release.apk aligned.apk
apksigner sign --ks quickgesture.jks --ks-key-alias quickgesture \
  --ks-pass pass:你的密码 --key-pass pass:你的密码 --out QuickGesturePlus-release.apk aligned.apk
```

### 自动发布（GitHub Actions）

- 推送 `v*` tag，或手动运行 `Release APK` workflow（`.github/workflows/release.yml`）会自动构建、16 KB 对齐重签，并把 APK 与 `SHA256SUMS.txt` 上传到 GitHub Release。
- 私钥不入库：先在仓库 **Settings → Secrets and variables → Actions** 配置以下 Secrets，然后打 tag 发布：

| Secret | 内容 |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 quickgesture.jks` 的输出 |
| `SIGNING_STORE_PASSWORD` | keystore 密码 |
| `SIGNING_KEY_ALIAS` | 密钥 alias（如 `quickgesture`） |
| `SIGNING_KEY_PASSWORD` | key 密码 |

```bash
git tag v3.4 && git push origin v3.4
```

- 普通 `main` / PR 由 `.github/workflows/build-apk.yml` 只构建 debug 包，不接触签名密钥。

- 日志保留 7 天；目标 scheme 等在 `AppPrefs`；事件日志在 `EventLog`。
