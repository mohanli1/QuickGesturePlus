package com.mohanli1.quickgestureplus

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider

private const val REQUEST_SHIZUKU = 10086

private val OkColor = Color(0xFF34C759)
private val WarnColor = Color(0xFFFF9F0A)
private val ErrColor = Color(0xFFFF3B30)
private val GrayColor = Color(0xFF8E8E93)

@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var monitoring by remember { mutableStateOf(AppPrefs.isMonitoring(ctx)) }
    var targetSaved by remember { mutableStateOf(AppPrefs.getTargetUri(ctx)) }
    var targetInput by remember { mutableStateOf(TextFieldValue(targetSaved)) }
    var vibrate by remember { mutableStateOf(AppPrefs.isVibrateTriggerEnabled(ctx)) }
    var manualGuard by remember { mutableStateOf(AppPrefs.isManualGuardEnabled(ctx)) }
    var triggerMode by remember { mutableStateOf(AppPrefs.getTriggerMode(ctx)) }
    var hideRecents by remember { mutableStateOf(AppPrefs.isHideRecentsEnabled(ctx)) }
    var tab by remember { mutableStateOf(0) }
    var guardEnabled by remember { mutableStateOf(AppPrefs.isGuardEnabled(ctx)) }
    var guardMode by remember { mutableStateOf(AppPrefs.getGuardMode(ctx)) }
    var guardRunning by remember { mutableStateOf(false) }
    var serviceEnabled by remember { mutableStateOf(BackTapAccessibilityService.isServiceEnabled(ctx)) }
    var events by remember { mutableStateOf(BackTapAccessibilityService.getEvents()) }
    var rootOk by remember { mutableStateOf<Boolean?>(null) }
    var shizukuAlive by remember { mutableStateOf(false) }
    var shizukuGranted by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf("") }
    var shizukuTick by remember { mutableStateOf(0) }
    var showLicense by remember { mutableStateOf(false) }
    var perms by remember { mutableStateOf(PermissionChecks.snapshot(ctx)) }

    val summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val primary = MiuixTheme.colorScheme.primary

    // 每秒刷新运行状态、权限检查与日志
    LaunchedEffect(Unit) {
        while (true) {
            serviceEnabled = BackTapAccessibilityService.isServiceEnabled(ctx)
            events = BackTapAccessibilityService.getEvents()
            perms = withContext(Dispatchers.IO) { PermissionChecks.snapshot(ctx) }
            delay(1000)
        }
    }

    // 初次进入：在 IO 线程检测 root / 守护 / Shizuku，避免卡主线程
    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) {
            val root = KeepAlive.hasRoot()
            val running = KeepAlive.isGuardRunning()
            val alive = KeepAlive.isShizukuAlive()
            val granted = KeepAlive.isShizukuGranted()
            listOf(root, running, alive, granted)
        }
        rootOk = result[0] as Boolean
        guardRunning = result[1] as Boolean
        shizukuAlive = result[2] as Boolean
        shizukuGranted = result[3] as Boolean
    }

    // Shizuku 授权结果回调
    DisposableEffect(Unit) {
        val handler = Handler(Looper.getMainLooper())
        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_SHIZUKU) {
                handler.post {
                    Toast.makeText(
                        ctx,
                        if (grantResult == PackageManager.PERMISSION_GRANTED) {
                            "Shizuku 已授权，可开启后台守护"
                        } else {
                            "Shizuku 授权被拒绝"
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                    shizukuTick++
                }
            }
        }
        try {
            Shizuku.addRequestPermissionResultListener(listener)
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                Shizuku.removeRequestPermissionResultListener(listener)
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(shizukuTick) {
        val pair = withContext(Dispatchers.IO) {
            KeepAlive.isShizukuAlive() to KeepAlive.isShizukuGranted()
        }
        shizukuAlive = pair.first
        shizukuGranted = pair.second
    }

    // ── 动作 ────────────────────────────────────────────────

    fun saveTarget() {
        val value = targetInput.text.trim()
        if (!Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.+").matches(value)) {
            Toast.makeText(ctx, "格式不对，示例：likejz://ai-scan", Toast.LENGTH_SHORT).show()
            return
        }
        AppPrefs.setTargetUri(ctx, value)
        targetSaved = value
        targetInput = TextFieldValue(value)
        Toast.makeText(ctx, "已保存，轻敲将打开 $value", Toast.LENGTH_SHORT).show()
    }

    fun testTarget() {
        val value = targetInput.text.trim()
        if (!Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.+").matches(value)) {
            Toast.makeText(ctx, "格式不对，示例：likejz://ai-scan", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(value))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            Toast.makeText(ctx, "未找到能打开 $value 的应用", Toast.LENGTH_SHORT).show()
        }
    }

    fun refreshKeepAlive() {
        if (busy.isNotEmpty()) return
        scope.launch {
            busy = "检测状态"
            val r = withContext(Dispatchers.IO) {
                KeepAlive.hasRoot() to KeepAlive.isGuardRunning()
            }
            val pair = withContext(Dispatchers.IO) {
                KeepAlive.isShizukuAlive() to KeepAlive.isShizukuGranted()
            }
            rootOk = r.first
            guardRunning = r.second
            shizukuAlive = pair.first
            shizukuGranted = pair.second
            busy = ""
        }
    }

    fun startGuard() {
        if (busy.isNotEmpty()) return
        scope.launch {
            busy = "启动守护"
            val result = withContext(Dispatchers.IO) { KeepAlive.startGuard() }
            delay(800)
            val running = if (result.ok) {
                withContext(Dispatchers.IO) { KeepAlive.isGuardRunning() }
            } else {
                false
            }
            val root = withContext(Dispatchers.IO) { KeepAlive.hasRoot() }
            val pair = withContext(Dispatchers.IO) {
                KeepAlive.isShizukuAlive() to KeepAlive.isShizukuGranted()
            }
            rootOk = root
            shizukuAlive = pair.first
            shizukuGranted = pair.second
            busy = ""
            if (result.ok) {
                guardEnabled = true
                guardMode = result.mode
                guardRunning = running
                AppPrefs.setGuardEnabled(ctx, true)
                AppPrefs.setGuardMode(ctx, result.mode)
                Toast.makeText(
                    ctx,
                    if (result.mode == "root") "Root 守护已启动" else "Shizuku 守护已启动",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                guardEnabled = false
                guardRunning = false
                AppPrefs.setGuardEnabled(ctx, false)
                AppPrefs.setGuardMode(ctx, "")
                Toast.makeText(ctx, result.message, Toast.LENGTH_LONG).show()
            }
            delay(600)
            serviceEnabled = BackTapAccessibilityService.isServiceEnabled(ctx)
        }
    }

    fun stopGuard() {
        if (busy.isNotEmpty()) return
        scope.launch {
            busy = "停止守护"
            withContext(Dispatchers.IO) { KeepAlive.stopGuard() }
            guardEnabled = false
            guardRunning = false
            guardMode = ""
            AppPrefs.setGuardEnabled(ctx, false)
            AppPrefs.setGuardMode(ctx, "")
            busy = ""
            Toast.makeText(ctx, "后台守护已停止", Toast.LENGTH_SHORT).show()
        }
    }

    fun repairNow() {
        if (busy.isNotEmpty()) return
        scope.launch {
            busy = "修复无障碍"
            val r = withContext(Dispatchers.IO) { KeepAlive.repair() }
            busy = ""
            val ok = r.code == 0 && r.out.contains("OK")
            Toast.makeText(
                ctx,
                if (ok) "已请求系统重新启用无障碍" else "修复失败：${r.out.take(80)}",
                Toast.LENGTH_LONG
            ).show()
            delay(700)
            serviceEnabled = BackTapAccessibilityService.isServiceEnabled(ctx)
            rootOk = withContext(Dispatchers.IO) { KeepAlive.hasRoot() }
        }
    }

    fun refreshPermissions() {
        scope.launch {
            perms = withContext(Dispatchers.IO) { PermissionChecks.snapshot(ctx) }
            Toast.makeText(ctx, "权限状态已刷新", Toast.LENGTH_SHORT).show()
        }
    }

    // ── 界面 ────────────────────────────────────────────────

    Scaffold(
        topBar = { TopAppBar(title = "快捷手势+") }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            SegmentedTabs(
                tabs = listOf("概览", "保活", "更多"),
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 10.dp)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 2.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    0 -> {
            // ① 运行状态
            Card {
                Column(Modifier.padding(16.dp)) {
                    val launcherModeNow = triggerMode == AppPrefs.MODE_LAUNCHER
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(
                                    if (launcherModeNow || serviceEnabled) OkColor else ErrColor,
                                    CircleShape
                                )
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    launcherModeNow -> "打开应用跳转已就绪"
                                    serviceEnabled -> "无障碍服务运行中"
                                    else -> "无障碍服务未开启"
                                },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    launcherModeNow -> "轻敲 / 点图标 → 静默执行 $targetSaved"
                                    serviceEnabled -> "轻敲背部 → $targetSaved"
                                    else -> "请先开启无障碍服务"
                                },
                                fontSize = 12.sp,
                                color = summaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!launcherModeNow && !serviceEnabled) {
                        Spacer(Modifier.height(12.dp))
                        Button(
                            text = "去开启无障碍服务",
                            onClick = {
                                try {
                                    ctx.startActivity(
                                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: Exception) {
                                }
                            },
                            submit = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Android 13+ 若开关是灰色，请到 应用信息 → 右上角 ⋮ → 允许受限设置",
                            fontSize = 11.sp,
                            color = summaryColor,
                            lineHeight = 16.sp
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("触发方式", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    SegmentedTabs(
                        tabs = listOf("静音触发", "打开应用跳转"),
                        selected = if (launcherModeNow) 1 else 0,
                        onSelect = { index ->
                            val mode = if (index == 1) AppPrefs.MODE_LAUNCHER else AppPrefs.MODE_RINGER
                            triggerMode = mode
                            AppPrefs.setTriggerMode(ctx, mode)
                            Toast.makeText(
                                ctx,
                                if (mode == AppPrefs.MODE_LAUNCHER) "已切换：打开应用跳转（不显示界面）"
                                else "已切换：静音触发",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (launcherModeNow)
                            "由系统快捷方式或支持「打开应用」的快捷手势（如部分 vivo 机型）启动本应用；触发后静默执行，不显示界面。改设置请点通知或长按图标 → 打开设置。"
                        else
                            "小米 / Redmi HyperOS 的背部轻敲设为「静音」或「切换响铃、振动和静音」，由无障碍服务监听后跳转。点桌面图标打开本设置页。",
                        fontSize = 12.sp,
                        color = summaryColor,
                        lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.outline
                    )
                    SuperSwitch(
                        title = "启用静音触发",
                        summary = when {
                            launcherModeNow -> "当前为打开应用跳转模式，此处仅控制静音触发"
                            monitoring -> "轻敲将打开 $targetSaved"
                            else -> "已暂停，轻敲不触发"
                        },
                        checked = monitoring,
                        onCheckedChange = {
                            monitoring = it
                            AppPrefs.setMonitoring(ctx, it)
                        },
                        insideMargin = DpSize(0.dp, 12.dp)
                    )
                    if (busy.isNotEmpty()) {
                        Text(
                            text = "$busy…",
                            fontSize = 12.sp,
                            color = primary
                        )
                    }
                }
            }

            // ② 自定义跳转目标
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("跳转目标", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "支持 URL Scheme，例如 likejz://ai-scan。保存后轻敲立即生效。",
                        fontSize = 12.sp,
                        color = summaryColor,
                        lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = targetInput,
                        onValueChange = { targetInput = it },
                        label = "URL Scheme",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            text = "保存",
                            onClick = { saveTarget() },
                            submit = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            text = "测试跳转",
                            onClick = { testTarget() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "当前生效：$targetSaved",
                            fontSize = 12.sp,
                            color = summaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "恢复默认",
                            fontSize = 12.sp,
                            color = primary,
                            modifier = Modifier.clickable {
                                targetInput = TextFieldValue(AppPrefs.DEFAULT_TARGET)
                                AppPrefs.setTargetUri(ctx, AppPrefs.DEFAULT_TARGET)
                                targetSaved = AppPrefs.DEFAULT_TARGET
                                Toast.makeText(ctx, "已恢复默认目标", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

                }
                1 -> {
            // ③ 保活
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("后台保活", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "HyperOS 可能回收无障碍服务。授予 Root 或 Shizuku 后，守护进程每 10 秒检查一次并自动重新启用；Root 守护独立于 App 进程。",
                        fontSize = 12.sp,
                        color = summaryColor,
                        lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(12.dp))

                    StatusLine(
                        label = "Root",
                        value = when (rootOk) {
                            null -> "检测中…"
                            true -> "已获取"
                            false -> "未获取"
                        },
                        color = when (rootOk) {
                            true -> OkColor
                            false -> summaryColor
                            null -> WarnColor
                        }
                    )
                    StatusLine(
                        label = "Shizuku",
                        value = when {
                            !shizukuAlive -> "未运行"
                            shizukuGranted -> "已授权"
                            else -> "已运行，未授权"
                        },
                        color = when {
                            !shizukuAlive -> summaryColor
                            shizukuGranted -> OkColor
                            else -> WarnColor
                        }
                    )
                    StatusLine(
                        label = "守护进程",
                        value = when {
                            guardEnabled && guardRunning -> "运行中（$guardMode）"
                            guardEnabled -> "已开启（未检测到运行）"
                            else -> "未开启"
                        },
                        color = when {
                            guardEnabled && guardRunning -> OkColor
                            guardEnabled -> WarnColor
                            else -> summaryColor
                        }
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            text = if (shizukuGranted) "刷新状态" else "授权 Shizuku",
                            onClick = {
                                if (shizukuGranted) {
                                    refreshKeepAlive()
                                } else if (shizukuAlive) {
                                    KeepAlive.requestShizukuPermission(REQUEST_SHIZUKU)
                                } else {
                                    Toast.makeText(
                                        ctx,
                                        "未检测到 Shizuku，请先在 Shizuku App 中启动服务",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            enabled = busy.isEmpty(),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            text = "立即修复",
                            onClick = { repairNow() },
                            enabled = busy.isEmpty(),
                            submit = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.outline
                    )
                    SuperSwitch(
                        title = "后台守护",
                        summary = if (guardEnabled) {
                            "已开启 · 优先 Root，其次 Shizuku"
                        } else {
                            "关闭（建议开启，需 Root 或 Shizuku）"
                        },
                        checked = guardEnabled,
                        onCheckedChange = { on ->
                            if (on) startGuard() else stopGuard()
                        },
                        enabled = busy.isEmpty(),
                        insideMargin = DpSize(0.dp, 12.dp)
                    )
                }
            }

            // ③.5 权限检查
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("权限检查", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "点某一行可直接去对应设置。若诊断日志有「已发出启动请求」却没跳转，先看「后台弹出界面」是否已允许。",
                        fontSize = 12.sp,
                        color = summaryColor,
                        lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(12.dp))

                    StatusLine(
                        label = "后台弹出界面",
                        value = perms.backgroundPopup.text,
                        color = levelColor(perms.backgroundPopup.level),
                        onClick = { openAppDetails(ctx) }
                    )
                    StatusLine(
                        label = "勿扰权限",
                        value = perms.dnd.text,
                        color = levelColor(perms.dnd.level),
                        onClick = { openDndSettings(ctx) }
                    )
                    StatusLine(
                        label = "电池优化",
                        value = perms.battery.text,
                        color = levelColor(perms.battery.level),
                        onClick = { requestIgnoreBatteryOptimization(ctx) }
                    )
                    StatusLine(
                        label = "自启动",
                        value = "需手动确认（系统未开放查询）",
                        color = WarnColor,
                        onClick = { openAppDetails(ctx) }
                    )
                    StatusLine(
                        label = "通知权限",
                        value = perms.notifications.text,
                        color = levelColor(perms.notifications.level),
                        onClick = { openAppDetails(ctx) }
                    )
                    val ringerModeNow = triggerMode == AppPrefs.MODE_RINGER
                    StatusLine(
                        label = "无障碍服务",
                        value = when {
                            !ringerModeNow -> "当前模式不需要"
                            serviceEnabled -> "已开启"
                            else -> "未开启"
                        },
                        color = when {
                            !ringerModeNow -> GrayColor
                            serviceEnabled -> OkColor
                            else -> ErrColor
                        },
                        onClick = if (ringerModeNow) {
                            {
                                try {
                                    ctx.startActivity(
                                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: Exception) {
                                }
                            }
                        } else null
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            text = "重新检查",
                            onClick = { refreshPermissions() },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            text = "应用详情",
                            onClick = { openAppDetails(ctx) },
                            submit = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // ④ 触发与兼容
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("触发与兼容", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    SuperSwitch(
                        title = "兼容模式",
                        summary = "轻敲后铃声变成「振动」也算触发（本机默认需要）",
                        checked = vibrate,
                        onCheckedChange = {
                            vibrate = it
                            AppPrefs.setVibrateTriggerEnabled(ctx, it)
                        },
                        insideMargin = DpSize(0.dp, 12.dp)
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.outline
                    )
                    SuperSwitch(
                        title = "抑制手动静音误触",
                        summary = "按音量键或在控制中心静音时不触发跳转（依据音量键与系统界面窗口判断）",
                        checked = manualGuard,
                        onCheckedChange = {
                            manualGuard = it
                            AppPrefs.setManualGuardEnabled(ctx, it)
                        },
                        insideMargin = DpSize(0.dp, 12.dp)
                    )
                }
            }

                }
                else -> {
            // 其他
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("其他", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    SuperSwitch(
                        title = "隐藏多任务界面卡片",
                        summary = "最近任务列表中不显示本应用（打开设置界面时生效）",
                        checked = hideRecents,
                        onCheckedChange = {
                            hideRecents = it
                            AppPrefs.setHideRecentsEnabled(ctx, it)
                        },
                        insideMargin = DpSize(0.dp, 12.dp)
                    )
                }
            }

            // ⑤ 使用说明
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("使用说明", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    GuideStep(
                        title = "方式一：打开应用跳转（不显示界面）",
                        body = "适用机型：系统快捷手势 / 背部轻敲可选「打开应用」的机型（如部分 vivo / OriginOS 机型），或其他能启动本应用的触发源。注意：小米 / Redmi HyperOS 的背部轻敲没有「打开应用」选项，请用方式二。\n" +
                                "「概览 → 触发方式」切到「打开应用跳转」；在支持的系统设置里选择「打开应用」→ 快捷手势+，或用系统快捷方式、手势 / 侧键映射、桌面图标、自动化打开 hycustomjump://jump。\n" +
                                "触发后静默执行跳转并立即退出，不显示界面；此模式下点桌面图标也会静默跳转，进入设置请点通知或长按图标 → 打开设置。此方式无需无障碍与保活。"
                    )
                    GuideStep(
                        title = "方式二：静音触发（小米 / HyperOS 用这个）",
                        body = "适用机型：小米 / Redmi HyperOS（背部轻敲只有「静音 / 振动 / 响铃」），以及其他只能把触发动作设为静音的机型 / 系统。\n" +
                                "「概览 → 触发方式」切到「静音触发」；系统背部轻敲设为「静音」或「切换响铃、振动和静音」，并保持「兼容模式」开启（本机轻敲后铃声变成振动）。\n" +
                                "由无障碍服务监听铃声广播后跳转；此模式下点桌面图标会打开设置界面。"
                    )
                    GuideStep(
                        title = "如何进入本设置界面",
                        body = "点通知栏常驻通知「快捷手势+」，或长按桌面图标 → 选择「打开设置」。也可从其他应用打开 hycustomjump://open。"
                    )
                    GuideStep(
                        title = "其他应用 / 自动化调用",
                        body = "任意应用启动 hycustomjump://jump，或直接启动本应用，即静默执行跳转；启动 hycustomjump://open 则打开本界面。"
                    )
                    GuideStep(
                        title = "常见问题",
                        body = "· 轻敲不触发：静音触发模式看状态是否为「无障碍服务运行中」及诊断日志；打开应用跳转模式确认触发方式已切换且触发源指向的是「快捷手势+」。\n" +
                                "· 日志有「已发出启动请求」却不跳转：到「保活 → 权限检查」确认「后台弹出界面」已允许（未允许时系统拦截不会报错，日志会在 4 秒后提示「未检测到目标界面」）。\n" +
                                "· 手动静音也跳转：打开「抑制手动静音误触」（仅静音触发模式）。\n" +
                                "· 手机原本处于静音/振动时轻敲不触发：先调回响铃。\n" +
                                "· 后台被杀：打开「后台守护」（Root 或 Shizuku），并允许自启动、后台弹出界面。\n" +
                                "· 不想出现在多任务：打开「更多 → 隐藏多任务界面卡片」。"
                    )
                }
            }

            // ⑥ 诊断日志
            Card {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "诊断日志（保留 7 天）",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "复制",
                            fontSize = 13.sp,
                            color = primary,
                            modifier = Modifier.clickable {
                                val text = events.asReversed().joinToString("\n")
                                    .ifBlank { "（暂无事件）" }
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                                        as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("backtap-log", text))
                                Toast.makeText(ctx, "已复制日志", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (events.isEmpty()) {
                        Text(
                            text = "暂无事件。开启无障碍后轻敲背部试试。",
                            fontSize = 12.sp,
                            color = summaryColor
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            events.asReversed().take(8).forEach { line ->
                                Text(
                                    text = line,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            }

            // ⑦ 关于与开源
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("关于与开源", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    val versionName = remember {
                        try {
                            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "3.3"
                        } catch (_: Exception) {
                            "3.3"
                        }
                    }
                    InfoRow(label = "版本", value = "v$versionName")
                    InfoRow(label = "包名", value = ctx.packageName)
                    InfoRow(
                        label = "开源协议",
                        value = "MIT License",
                        onClick = { showLicense = true }
                    )
                    InfoRow(
                        label = "项目仓库",
                        value = "github.com/mohanli1/QuickGesturePlus",
                        onClick = { openUrl(ctx, "https://github.com/mohanli1/QuickGesturePlus") }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "基于 JiXiangKing80/XiaoMiBackTapHTTP 改造，沿用「背部轻敲绑定静音 → 无障碍监听铃声广播」的思路。" +
                                "感谢原作者 JiXiangKing80，以及 Miuix、Shizuku 等开源项目。原项目的版权声明与 MIT 许可条款完整保留。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = summaryColor
                    )
                }
            }
                }
                }
            }
        }
    }

    if (showLicense) {
        Dialog(onDismissRequest = { showLicense = false }) {
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("MIT License", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = MIT_LICENSE,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        text = "关闭",
                        onClick = { showLicense = false },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedTabs(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(50))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        tabs.forEachIndexed { index, title ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (active) MiuixTheme.colorScheme.primary else Color.Transparent
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = if (active) Color.White else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            modifier = Modifier.width(76.dp)
        )
        Text(
            text = value,
            fontSize = 14.sp,
            color = if (onClick != null) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            },
            modifier = Modifier.weight(1f)
        )
        if (onClick != null) {
            Text(
                text = "›",
                fontSize = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}

@Composable
private fun GuideStep(title: String, body: String) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = body,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun StatusLine(
    label: String,
    value: String,
    color: Color,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            modifier = Modifier.width(96.dp)
        )
        Box(
            Modifier
                .size(7.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            color = color,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (onClick != null) {
            Text(
                text = "›",
                fontSize = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}

@Composable
private fun levelColor(level: PermissionChecks.Level): Color = when (level) {
    PermissionChecks.Level.OK -> OkColor
    PermissionChecks.Level.WARN -> WarnColor
    PermissionChecks.Level.BAD -> ErrColor
    PermissionChecks.Level.NA -> GrayColor
}

private fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        Toast.makeText(ctx, "无法打开链接：$url", Toast.LENGTH_LONG).show()
    }
}

private const val MIT_LICENSE = """MIT License

Copyright (c) 2026 JiXiangKing80
Copyright (c) 2026 mohanli1 (modifications for QuickGesturePlus / 快捷手势+)

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE."""

private fun openDndSettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        Toast.makeText(ctx, "请到通知设置里手动授予勿扰权限", Toast.LENGTH_LONG).show()
    }
}

private fun openAppDetails(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${ctx.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        Toast.makeText(
            ctx,
            "在「权限管理 / 其他权限」里允许「后台弹出界面」，并打开自启动",
            Toast.LENGTH_LONG
        ).show()
    } catch (_: Exception) {
        Toast.makeText(ctx, "请到系统设置里手动授权", Toast.LENGTH_LONG).show()
    }
}

private fun requestIgnoreBatteryOptimization(ctx: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        try {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
                ctx.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${ctx.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } else {
                Toast.makeText(ctx, "已经忽略电池优化", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(ctx, "请到省电设置里手动设为无限制", Toast.LENGTH_LONG).show()
        }
    }
}
