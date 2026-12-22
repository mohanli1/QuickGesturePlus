# 快捷手势+

小米 / HyperOS 背部轻敲 → 自定义 URL Scheme 跳转工具（Miuix UI），纯本地、不联网。

> **来源与致谢**：本项目基于 [JiXiangKing80/XiaoMiBackTapHTTP](https://github.com/JiXiangKing80/XiaoMiBackTapHTTP)
> （MIT License，Copyright (c) 2026 JiXiangKing80）改造，沿用其「背部轻敲绑定静音 → 无障碍服务接收铃声广播」
> 的技术思路，将触发后的动作由发送 HTTP 请求改为打开 URL Scheme。原项目的版权声明与许可条款完整保留，
> 感谢原作者 JiXiangKing80 的开源工作。

## 与原项目的区别

| | XiaoMiBackTapHTTP（原项目） | 快捷手势+（本项目） |
|---|---|---|
| 触发后动作 | 发送自定义 HTTP 请求 | 打开任意 URL Scheme（默认 `likejz://ai-scan`） |
| 网络权限 | 需要联网 | **不申请 `INTERNET` 权限，全程离线** |
| 界面 | 传统布局 | Miuix（HyperOS 风格）Compose UI，深浅色自适应 |
| 触发方式 | 固定 | 应用内切换「静音触发」/「打开应用跳转」 |
| 无障碍保活 | 无 | Root / Shizuku 守护脚本、开机自启、一键修复 |
| 外部调用 | 无 | `hycustomjump://jump` 静默跳转、`hycustomjump://open` 打开设置 |
| 其他 | — | 误触抑制、7 天诊断日志、多任务隐藏、矢量图标 |

## 原理

背部轻敲两下绑定系统的「静音」动作。系统执行时会把铃声切到静音或振动，并发出
`RINGER_MODE_CHANGED_ACTION` 广播。本应用的无障碍服务监听该广播，识别到触发后
还原触发前的铃声，再用 `Intent.VIEW` 打开你设置的 URL Scheme（默认 `likejz://ai-scan`）。

若机型支持把背部轻敲直接设为「打开应用」，则不需要经过铃声广播：系统轻敲时启动本应用的透明跳转入口，
直接静默执行同一个 URL Scheme（对应「打开应用跳转」模式）——这条链路不依赖无障碍服务。

- 使用系统原生背部轻敲识别，不常驻传感器，不截图，不依赖 HTTP。
- 除无障碍服务保活外不读取任何无障碍事件（`canRetrieveWindowContent=false`）。
- 没有网络权限。

## 功能

- Miuix（HyperOS 风格）界面，自动适配深色模式。
- 自定义跳转目标：任意 URL Scheme，支持保存、测试、恢复默认。
- 轻敲监听开关（也可在通知栏暂停/恢复）。
- 兼容模式：轻敲后铃声变成「振动」也算触发（默认开启，适配部分 HyperOS 机型）。
- 后台保活：
  - Root：`su` 启动独立守护脚本 `/data/local/tmp/hy_custom_jump_guard.sh`，每 10 秒检查一次
    `enabled_accessibility_services` 与 `accessibility_enabled`，被系统清掉后自动写回。
  - Shizuku：以 shell（uid 2000）身份执行同一脚本 / 一次性修复，不需要 App 常驻。
  - 支持开机自动拉起守护（需自启动权限）。
- 一键修复无障碍、诊断日志（落盘保留 7 天，可复制）。
- 误触抑制：音量键 / 系统界面窗口出现时判定为手动静音，不触发跳转（默认开启）。
- 触发方式可在应用内切换：
  - 「静音触发」：无障碍监听铃声广播，点桌面图标进入设置页；
  - 「打开应用跳转」：系统背部轻敲设为「打开应用 → 快捷手势+」，桌面图标 / 轻敲 / 外部启动均静默执行跳转，
    不显示界面；设置从通知栏或长按图标「打开设置」进入。
- 其他应用调用：`hycustomjump://jump` 静默跳转，`hycustomjump://open` 打开设置。
- 多任务界面隐藏：最近任务列表不显示本应用（「更多」页可开关）。
- 界面分为「概览 / 保活 / 更多」三个标签页；使用说明内置于「更多」页。

## 使用

先安装并打开「快捷手势+」，在「概览 → 跳转目标」填写 URL Scheme 并保存、测试。
然后按**你的机型在系统「背部轻敲」里可选的触发动作**，二选一：

### 方式 A：轻敲「打开应用」（适用于支持轻敲自定义应用的机型，推荐）

部分较新的 HyperOS 机型/版本，背部轻敲动作里可以直接选「打开应用」。这条链路不显示界面，也不需要无障碍与保活：

1. 打开「快捷手势+」→「概览 → 触发方式」切到「打开应用跳转」。
2. 系统设置 → 更多设置 → 快捷手势 → 背部轻敲 → 轻敲两下 → 选择「打开应用」→ 选择「快捷手势+」。
3. 完成。轻敲后静默执行跳转并立即退出；此模式下桌面图标也会静默跳转，进入设置请点通知栏通知或长按图标 →「打开设置」。

### 方式 B：轻敲「静音」（适用于轻敲动作只有静音 / 振动 / 响铃的机型）

1. 打开「快捷手势+」→「概览 → 触发方式」切到「静音触发」。
2. 系统设置 → 更多设置 → 快捷手势 → 背部轻敲 → 轻敲两下 → 选择「静音」（或「切换响铃、振动和静音」）。
3. 开启无障碍服务（Android 13+ 若开关灰色，先到 应用信息 → 右上角 ⋮ → 允许受限设置）。
4. 授予「勿扰」权限（`setRingerMode` 还原铃声需要）。
5. 应用信息 → 权限管理 → 允许「后台弹出界面」，并打开自启动、省电设为无限制。
6. 若轻敲后铃声变成「振动」而非完全静音，保持「保活 → 兼容模式」开启（默认开启）。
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
- **机型适用**：适用于系统设置里带「背部轻敲」的小米 / Redmi（HyperOS）设备，但具体可用哪种方式取决于该机型提供的轻敲动作：
  - 轻敲动作可选「打开应用」→ 用**方式 A**（不显示界面，无需无障碍/保活）；
  - 轻敲动作只有「静音 / 振动 / 响铃」→ 用**方式 B**（需要无障碍监听）。
  - HyperOS 版本和机型不同，选项有差异；若轻敲动作里既没有「打开应用」也没有「静音」，则本应用不适用。
- **方式 B（静音触发）的固有限制**：手机本来处于静音时，轻敲会切回响铃而不触发；手动在控制中心点静音或用音量键切到振动
  会被当成一次触发，这是铃声广播方案无法区分来源导致的。方式 A 不经过铃声广播，不受此限制。
- 守护脚本位于 `/data/local/tmp/hy_custom_jump_guard.sh`，停止守护时会被结束并清理。
- 系统升级或重启后可能要求重新授权（无障碍、后台弹出界面、自启动等）。

## 风险提示与规避

本应用会申请**无障碍服务**，并可选使用 **Root / Shizuku** 保活，请在使用前了解以下风险：

| 风险 | 说明 | 规避方式 |
|---|---|---|
| 无障碍权限敏感 | Android 的无障碍服务可读取界面内容。本应用已声明 `canRetrieveWindowContent=false`，只监听铃声模式广播和音量键事件，不读取窗口内容、不截屏 | 只从本仓库或可信来源安装；核对包名 `com.backtap.httpfire` 与签名；不使用时在系统设置关闭无障碍 |
| Root / Shizuku 守护 | 脚本以 Root 或 shell（uid 2000）身份每 10 秒检查一次 `accessibility_enabled` 与 `enabled_accessibility_services`，被系统清掉时写回本应用条目 | 脚本只维护本应用自己的条目、保留其他无障碍服务，源码见 `KeepAlive.kt` 可自行审阅；仅在无障碍被系统回收时开启，不用时在应用内「停止守护」；Root 权限建议只授予可信设备 |
| 外部应用触发 | 任何应用都可调用 `hycustomjump://jump`；在「打开应用跳转」模式下，桌面图标 / 轻敲也会立即执行跳转 | 只设置可信的 URL Scheme；不需要时可关闭监听开关（通知栏可暂停）；跳转目标请填官方应用的 scheme，避免打开来历不明的页面 |
| 误触发（仅方式 B） | 在控制中心手动点静音、或静音状态下调整音量，可能被识别为一次轻敲 | 保持「防误触」开启（音量键 1.2s、系统界面窗口 0.8s 内忽略），并保留 3 秒冷却 |
| 诊断日志 | 日志仅保存在本机 `filesDir/events.log`，保留 7 天、最多 3000 条，记录铃声模式变化与触发结果，不含窗口内容或输入内容 | 不联网、不上传；复制并分享日志前请自行检查其中是否含有敏感时间信息 |
| 签名密钥 | 仓库中 `quickgesture.jks` 为公开的测试密钥（密码 `android`），仅用于个人安装与覆盖升级 | 仅自行使用/测试；如需公开发布，请更换为自己的密钥并妥善保管；签名变更需卸载重装（会清空应用设置与日志） |
| 开机自启与后台弹出界面 | 为保活与静默跳转使用的系统权限 | 如不需要可在「更多」中关闭相关开关与「多任务隐藏」 |

## 致谢与许可证

- 感谢 [JiXiangKing80/XiaoMiBackTapHTTP](https://github.com/JiXiangKing80/XiaoMiBackTapHTTP) 提供原始实现与「背部轻敲 + 无障碍广播」的技术思路。
- 感谢 [Miuix](https://github.com/miuix-kotlin/miuix) 提供 HyperOS 风格 Compose UI 组件、[Shizuku](https://github.com/RikkaApps/Shizuku) 提供 shell 权限调用方案。
- 本项目以 [MIT License](LICENSE) 发布，原项目版权声明与许可条款予以保留。

## 构建与签名

- 配置：Gradle 8.5 + JDK 17 + compileSdk 34。
- Release 构建使用仓库内的 `quickgesture.jks`（storePassword / keyPassword: `android`，alias: `androiddebugkey`），
  与早期 debug 包同一把密钥，可直接覆盖安装。
- Release 包需再做一次 16 KB 页对齐并重签（AGP 8.2 不会自动做）：

```bash
gradle assembleRelease
zipalign -f -P 16 4 app/build/outputs/apk/release/app-release.apk aligned.apk
apksigner sign --ks quickgesture.jks --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias androiddebugkey --out QuickGesturePlus-release.apk aligned.apk
```

- 日志保留 7 天；目标 scheme 等在 `AppPrefs`；事件日志在 `EventLog`。
