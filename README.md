# BackTapHTTP

BackTapHTTP is an open-source Android utility that turns the back-tap gesture on supported Xiaomi / HyperOS devices into a configurable HTTP request.

It is designed as a small, local-first bridge for personal automation, smart-home controls, webhooks, and self-hosted services. The app does not provide a cloud backend and does not require an account.

> Xiaomi and HyperOS are trademarks of their respective owners. Device support depends on the system version and vendor configuration.

## Why this project exists

Android does not expose a portable API for every vendor-specific back-tap gesture. On supported Xiaomi / HyperOS devices, the system can map the gesture to a mute action. BackTapHTTP observes that system event, restores the previous audio state, and sends the request configured by the user.

This makes a device gesture useful for local automation without requiring a companion cloud service:

- trigger a self-hosted webhook;
- control a smart-home endpoint;
- call a personal server action;
- send a JSON, form, or empty request to an API you control.

## Features

- Back-tap trigger through the system mute action.
- `GET`, `POST`, `PUT`, `DELETE`, and `PATCH` requests.
- Custom request headers.
- JSON, form, or empty request bodies.
- Manual request testing from the app.
- Persistent local request logs with bounded retention.
- Foreground-service mode to reduce background process reclaim.
- In-app links for common MIUI / HyperOS battery and autostart settings.
- A local status view for service state and recent request results.

## How it works

1. Map the device's back-tap gesture to **Mute** in system settings.
2. Enable the BackTapHTTP accessibility service.
3. Configure a URL, method, headers, and optional body in the app.
4. When the system reports the mute action, the service restores the audio state and sends the configured request.

The exact behavior depends on the device model and MIUI / HyperOS release. The app cannot make an unsupported device expose back-tap events.

## Requirements

- Android Studio (a current stable version is recommended).
- Android SDK with `compileSdk 34`.
- Android 8.0 (API 26) or newer.
- A Xiaomi / HyperOS device that supports back tap and allows the gesture to be mapped to mute.

## Device compatibility

Compatibility is capability-based rather than guaranteed by a single Android version. The trigger path requires all of the following:

| Environment | Support status | Notes |
| --- | --- | --- |
| Android 8.0+ | Build/runtime target | The app declares `minSdk 26`; vendor background policies still apply. |
| Xiaomi device with a back-tap setting | Required | The device must expose back tap and allow it to be mapped to **Mute**. |
| MIUI / HyperOS with the accessibility service enabled | Required | The service must be allowed to run and control the mute state. |
| Autostart and battery restrictions | Device-dependent | Enable the vendor's autostart and unrestricted-battery options for more reliable delivery. |
| Other Android vendors or devices without the mute mapping | Not supported by default | Android has no portable API for this vendor-specific gesture bridge. |

The repository does not claim universal support for a particular Xiaomi model or HyperOS release. When reporting compatibility, include the exact device model, Android version, MIUI / HyperOS version, whether back tap can be mapped to mute, and whether the service remains active in the background.

## Build from source

```bash
git clone https://github.com/JiXiangKing80/XiaoMiBackTapHTTP.git
cd XiaoMiBackTapHTTP
./gradlew assembleDebug
```

On Windows:

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions runs the same `assembleDebug` task with Gradle 8.5 on every push and pull request targeting `main`. The workflow artifact is available from the completed Actions run.

## Setup

1. Install the APK and open BackTapHTTP.
2. In system settings, set the back-tap gesture to **Mute**. The exact path varies by device; it is usually under gesture or shortcut settings.
3. Enable the app's accessibility service when prompted.
4. Configure the target URL, method, headers, body type, and body.
5. Use **Test request** before enabling the gesture workflow.
6. For reliable background operation, allow autostart, disable battery optimization, and lock the app in recent tasks when those options are available.

Some devices may also accept the following ADB setting, but this is vendor- and version-dependent:

```bash
adb shell settings put system back_double_tap "mute"
```

## Permissions and privacy

The app uses these Android capabilities for the stated purposes:

- `BIND_ACCESSIBILITY_SERVICE`: observe the system event used as the gesture bridge.
- `MODIFY_AUDIO_SETTINGS` and `ACCESS_NOTIFICATION_POLICY`: restore and control the mute state when permitted by Android.
- `FOREGROUND_SERVICE`: keep the trigger service more reliable in the background.
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`: open the system setting that can reduce background restrictions.
- `INTERNET`: send the request configured by the user.

BackTapHTTP has no project-owned cloud service, analytics backend, or account system. Configuration and request logs are stored locally by the app. The destination URL, headers, and body are user-controlled; use HTTPS and do not put secrets into screenshots, issue reports, or shared configuration. Only configure endpoints that you own or are authorized to call.

The accessibility service is used for this gesture bridge. Android displays the system's accessibility-service disclosure and permission controls; users should review those controls before enabling it.

## Known limitations

- Back-tap support is vendor- and version-dependent.
- System battery and background restrictions can prevent reliable delivery.
- A device may not expose the mute event in the same way across MIUI / HyperOS releases.
- Network failures, timeouts, authentication errors, and server responses are recorded as request results; the app cannot guarantee that a remote service accepted a request.

## Contributing

Bug reports and pull requests are welcome. Please include the device model, Android / HyperOS version, reproduction steps, expected behavior, and relevant logs with credentials removed.

When proposing a change, keep the app local-first, avoid adding telemetry without an explicit opt-in, and document any new permission or data flow.

## Roadmap

- Add focused tests for request configuration, log retention, and retry/error handling.
- Publish versioned release APKs with checksums and change notes.
- Expand the compatibility matrix with community-verified device reports.

## License

BackTapHTTP is released under the [MIT License](LICENSE).

---

## 中文说明

BackTapHTTP 是一个开源 Android 工具：在支持的小米 / 澎湃 OS 设备上，将背部轻敲动作转换为用户配置的 HTTP 请求，可用于智能家居、Webhook、个人服务器和自托管服务。

项目不提供云端后台，也不要求账号。应用通过系统“静音”动作作为手势桥接，监听事件后恢复音量状态，并向用户配置的地址发送请求。具体行为取决于机型和 MIUI / 澎湃 OS 版本。

支持 `GET`、`POST`、`PUT`、`DELETE`、`PATCH`，自定义 Header，以及 JSON、表单或空 Body。配置和请求日志保存在本地。请使用 HTTPS，只配置你拥有或获授权访问的接口，不要在截图或 Issue 中暴露密钥。

构建环境：Android Studio、`compileSdk 34`、最低 Android 8.0（API 26）。

项目目前处于早期阶段，欢迎提交带有机型、系统版本、复现步骤和脱敏日志的 Issue 或 Pull Request。详见上面的英文文档和 [MIT License](LICENSE)。
