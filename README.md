# 快捷手势+

小米 / HyperOS 背部轻敲 → 自定义 URL Scheme 跳转工具（Miuix UI）。

## 原理

背部轻敲两下绑定系统的「静音」动作。系统执行时会把铃声切到静音或振动，并发出
`RINGER_MODE_CHANGED_ACTION` 广播。本应用的无障碍服务监听该广播，识别到触发后
还原触发前的铃声，再用 `Intent.VIEW` 打开你设置的 URL Scheme（默认 `likejz://ai-scan`）。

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

1. 设置 → 更多设置 → 快捷手势 → 背部轻敲 → 轻敲两下 → 选择「静音」。
2. 安装并打开「hy自定义跳转」：
   - 开启无障碍服务（Android 13+ 若开关灰色，先到 应用信息 → 右上角 ⋮ → 允许受限设置）。
   - 授予「勿扰」权限（`setRingerMode` 还原铃声需要）。
   - 应用信息 → 权限管理 → 允许「后台弹出界面」，并打开自启动、省电设为无限制。
3. 在「跳转目标」中填写 URL Scheme 并保存、测试。
4. 如无障碍仍被系统回收：在「后台保活」里授权 Shizuku 或授予 Root，打开「后台守护」。

## 构建

- JDK 17、Gradle 8.5、Android SDK Platform 34、Build-Tools 34.0.0
- Kotlin 2.0.21（Compose Compiler Plugin 同版本）、AGP 8.2.2
- 依赖：Miuix `top.yukonga.miuix.kmp:miuix-android:0.2.9`、Shizuku API/Provider 13.1.5

```bash
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

## 说明

- 包名保持 `com.backtap.httpfire`，可覆盖安装旧版。
- 手机本来处于静音时，轻敲会切回响铃而不触发；手动在控制中心点静音或用音量键切到振动
  会被当成一次触发，这是铃声广播方案无法区分来源的固有限制。
- 守护脚本位于 `/data/local/tmp/hy_custom_jump_guard.sh`，停止守护时会被结束并清理。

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
