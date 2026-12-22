package com.mohanli1.quickgestureplus

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/**
 * 核心无障碍服务
 *
 * 原理：背部轻敲 → 系统执行「静音」（部分机型是变成振动）→ 收到
 * RINGER_MODE_CHANGED_ACTION 广播 → 还原原铃声 → 用 ACTION_VIEW
 * 打开用户自定义的 URL Scheme（默认 likejz://ai-scan）。
 */
class BackTapAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "BackTapService"

        // 冷却时间（毫秒），防止短时间内重复触发
        private const val COOLDOWN_MS = 3000L

        // 误触抑制时间窗：铃声变化前后这段时间内出现音量键 / 系统界面操作，就认为不是背部轻敲
        private const val MANUAL_KEY_WINDOW_MS = 1200L
        private const val MANUAL_UI_WINDOW_MS = 800L

        // 发出启动请求后，等待目标窗口出现的超时时间
        private const val LAUNCH_VERIFY_MS = 4000L

        // 这些包名出现窗口变化，说明用户在系统界面里操作（音量条、控制中心、电源菜单、锁屏）
        private val SYSTEM_UI_PACKAGES = setOf(
            "com.android.systemui",
            "com.miui.securitycenter",
            "com.miui.powerkeeper"
        )

        // 通知相关常量
        private const val CHANNEL_ID = "backtap_status"
        private const val NOTIFICATION_ID = 1

        // 通知栏切换按钮的广播 Action
        const val ACTION_TOGGLE = "com.mohanli1.quickgestureplus.ACTION_TOGGLE"

        /** 服务实例是否存活（内存中） */
        var isRunning = false
            private set

        /** App 内手动切换静音时置 true，服务会跳过一次拦截 */
        @Volatile
        var skipNextRingerChange = false

        /**
         * 检查无障碍服务是否已启用
         * 优先使用 AccessibilityManager API（兼容 MIUI/HyperOS），
         * 再用 isRunning 内存标记作为兜底
         */
        fun isServiceEnabled(context: Context): Boolean {
            if (isRunning) return true

            try {
                val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE)
                        as android.view.accessibility.AccessibilityManager
                val enabledServices = am.getEnabledAccessibilityServiceList(
                    android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
                )
                val found = enabledServices.any {
                    it.resolveInfo.serviceInfo.packageName == context.packageName &&
                            it.resolveInfo.serviceInfo.name == BackTapAccessibilityService::class.java.name
                }
                if (found) return true
            } catch (_: Exception) {
            }

            try {
                val raw = android.provider.Settings.Secure.getString(
                    context.contentResolver,
                    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                val myComponent = "${context.packageName}/${BackTapAccessibilityService::class.java.name}"
                return raw.contains(myComponent)
            } catch (_: Exception) {
            }

            return false
        }

        // ── 配置读写（委托给 AppPrefs，保持旧键值兼容） ──
        fun isMonitoring(context: Context): Boolean = AppPrefs.isMonitoring(context)

        fun setMonitoring(context: Context, enabled: Boolean) {
            AppPrefs.setMonitoring(context, enabled)
        }

        fun isVibrateTriggerEnabled(context: Context): Boolean =
            AppPrefs.isVibrateTriggerEnabled(context)

        fun setVibrateTriggerEnabled(context: Context, enabled: Boolean) {
            AppPrefs.setVibrateTriggerEnabled(context, enabled)
        }

        // ── 诊断事件（落盘保留 7 天，主界面可查看） ──
        fun addEvent(msg: String) {
            EventLog.add(msg)
        }

        fun getEvents(): List<String> = EventLog.recent()
    }

    // 上次触发时间戳，用于冷却判断
    private var lastTriggerTime = 0L

    // 标记：当前的铃声变化是否由本服务还原操作引起（避免死循环）
    private var isSelfReverting = false

    // 记录最近一次稳定状态下的铃声模式，用于触发后还原
    private var lastRingerMode = AudioManager.RINGER_MODE_NORMAL

    // 误触抑制：最近一次音量键按下、最近一次系统界面窗口变化的时间与包名
    @Volatile private var lastVolumeKeyTime = 0L
    @Volatile private var lastSystemUiWindowTime = 0L
    @Volatile private var lastSystemUiPkg = ""

    // 启动结果确认：发出启动请求后等待目标窗口出现，超时则记录「可能被拦截」
    @Volatile private var pendingLaunchAt = 0L
    @Volatile private var pendingLaunchTarget = ""
    private val mainHandler = Handler(Looper.getMainLooper())
    private val launchVerifyRunnable = Runnable {
        if (pendingLaunchAt == 0L) return@Runnable
        pendingLaunchAt = 0L
        addEvent("未检测到目标界面(${pendingLaunchTarget})：可能被「后台弹出界面」权限拦截")
    }

    private lateinit var audioManager: AudioManager
    private lateinit var notificationManager: NotificationManager

    // 动态注册的广播接收器
    private var ringerReceiver: BroadcastReceiver? = null
    private var toggleReceiver: BroadcastReceiver? = null
    private var zenReceiver: BroadcastReceiver? = null

    // 监听 SharedPreferences 变化，及时更新通知
    private var prefsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    // ═══════════════════════════════════════════════════════════
    // 生命周期
    // ═══════════════════════════════════════════════════════════

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        EventLog.init(applicationContext)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        lastRingerMode = audioManager.ringerMode

        createNotificationChannel()
        registerRingerModeReceiver()   // 监听静音/振动变化
        registerToggleReceiver()       // 监听通知栏切换按钮
        registerPrefsListener()        // 监听 SharedPreferences 变化
        registerZenReceiver()          // 诊断：观察勿扰状态

        try {
            goForeground()
        } catch (e: Exception) {
            Log.e(TAG, "转前台失败: ${e.message}")
        }

        addEvent("服务已连接，当前铃声模式=${modeName(audioManager.ringerMode)}")
    }

    /**
     * 只做一件事：记录系统界面（音量条 / 控制中心 / 电源菜单）刚出现过，
     * 用于区分「手动静音」与「背部轻敲」。不读取任何窗口内容。
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in SYSTEM_UI_PACKAGES) {
            lastSystemUiWindowTime = System.currentTimeMillis()
            lastSystemUiPkg = pkg
        }
        // 发出了启动请求：看到其他应用的窗口出现，说明跳转确实生效了
        if (pendingLaunchAt != 0L && pkg != packageName && pkg !in SYSTEM_UI_PACKAGES) {
            pendingLaunchAt = 0L
            mainHandler.removeCallbacks(launchVerifyRunnable)
            addEvent("跳转已确认：目标界面出现(${pendingLaunchTarget})")
        }
    }

    /** 记录音量键按下（需在配置里声明 flagRequestFilterKeyEvents）；只观察，不拦截按键 */
    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event != null && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_VOLUME_MUTE -> lastVolumeKeyTime = System.currentTimeMillis()
            }
        }
        return false
    }

    override fun onInterrupt() {
        addEvent("服务被中断")
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        pendingLaunchAt = 0L
        mainHandler.removeCallbacks(launchVerifyRunnable)
        unregisterRingerReceiver()
        unregisterToggleReceiver()
        unregisterPrefsListener()
        unregisterZenReceiver()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        addEvent("服务已销毁")

        // 开启了后台守护时，服务被系统回收的瞬间再尝试修复一次
        if (AppPrefs.isGuardEnabled(this) && AppPrefs.isMonitoring(this)) {
            Thread {
                val r = KeepAlive.repair()
                Log.i(TAG, "onDestroy 尝试修复无障碍: code=${r.code} out=${r.out}")
            }.start()
        }
    }

    // ═══════════════════════════════════════════════════════════
    // 通知栏（低优先级，不会打扰用户）
    // ═══════════════════════════════════════════════════════════

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "快捷手势+", NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "显示监听状态和快捷开关"
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    /** 构建状态通知（不显示跳转目标/指令，避免在通知栏暴露 scheme） */
    private fun buildNotification(): android.app.Notification {
        val monitoring = AppPrefs.isMonitoring(this)

        val toggleIntent = Intent(ACTION_TOGGLE).setPackage(packageName)
        val togglePending = PendingIntent.getBroadcast(
            this, 0, toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 点通知进入设置界面：必须带 OPEN_UI 标记，否则会被当作一次静默跳转
        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_UI
        }
        val openPending = PendingIntent.getActivity(
            this, 1, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val launcherMode = AppPrefs.getTriggerMode(this) == AppPrefs.MODE_LAUNCHER
        val statusText = when {
            launcherMode -> "轻敲打开应用 · 静默执行"
            monitoring -> "监听中"
            else -> "已暂停"
        }
        val toggleText = if (monitoring) "暂停" else "恢复"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_gesture)
            .setContentTitle("快捷手势+")
            .setContentText(statusText)
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, toggleText, togglePending)
            .build()
    }

    /** 以前台服务模式启动，防止被系统杀掉 */
    private fun goForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    /** 更新通知内容（开关 / 目标变化时调用） */
    fun updateNotification() {
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    // ═══════════════════════════════════════════════════════════
    // 通知栏按钮点击接收器
    // ═══════════════════════════════════════════════════════════

    private fun registerToggleReceiver() {
        toggleReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != ACTION_TOGGLE) return
                val current = AppPrefs.isMonitoring(context)
                AppPrefs.setMonitoring(context, !current)
                addEvent("通知栏切换监听: ${!current}")
            }
        }
        val filter = IntentFilter(ACTION_TOGGLE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(toggleReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(toggleReceiver, filter)
        }
    }

    private fun unregisterToggleReceiver() {
        toggleReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
        toggleReceiver = null
    }

    // ═══════════════════════════════════════════════════════════
    // SharedPreferences 变化监听（同步通知栏）
    // ═══════════════════════════════════════════════════════════

    private fun registerPrefsListener() {
        val prefs = getSharedPreferences("backtap_config", MODE_PRIVATE)
        prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AppPrefs.KEY_MONITORING || key == AppPrefs.KEY_TARGET_URI) {
                updateNotification()
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    private fun unregisterPrefsListener() {
        prefsListener?.let {
            getSharedPreferences("backtap_config", MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(it)
        }
        prefsListener = null
    }

    // ═══════════════════════════════════════════════════════════
    // 核心：铃声模式变化监听
    // ═══════════════════════════════════════════════════════════

    private fun modeName(mode: Int): String = when (mode) {
        AudioManager.RINGER_MODE_SILENT -> "静音"
        AudioManager.RINGER_MODE_VIBRATE -> "振动"
        AudioManager.RINGER_MODE_NORMAL -> "响铃"
        else -> "未知($mode)"
    }

    private fun registerRingerModeReceiver() {
        ringerReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != AudioManager.RINGER_MODE_CHANGED_ACTION) return

                val extra = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)
                val newMode = if (extra >= 0) extra else audioManager.ringerMode
                addEvent("铃声广播: ${modeName(lastRingerMode)} → ${modeName(newMode)} (extra=$extra)")

                // ① 监听已暂停 → 只记录状态，不触发
                if (!AppPrefs.isMonitoring(context)) {
                    addEvent("监听已暂停，忽略")
                    lastRingerMode = newMode
                    return
                }

                // ② 是本服务自己还原引起的 → 只记录状态，避免死循环
                if (isSelfReverting) {
                    isSelfReverting = false
                    lastRingerMode = newMode
                    return
                }

                // ③ App 内手动切换静音 → 只记录状态，不触发
                if (skipNextRingerChange) {
                    skipNextRingerChange = false
                    lastRingerMode = newMode
                    addEvent("App 内手动切换，忽略")
                    return
                }

                // ④ 只认「变成静音」（或兼容模式下变成振动）
                val isSilent = newMode == AudioManager.RINGER_MODE_SILENT
                val isVibrate = newMode == AudioManager.RINGER_MODE_VIBRATE &&
                        AppPrefs.isVibrateTriggerEnabled(context)
                if (!isSilent && !isVibrate) {
                    lastRingerMode = newMode
                    return
                }

                val now = System.currentTimeMillis()

                // ④.5 触发方式为「打开应用跳转」时，静音/振动不再触发
                if (AppPrefs.getTriggerMode(context) != AppPrefs.MODE_RINGER) {
                    lastRingerMode = newMode
                    addEvent("当前为「打开应用跳转」模式，静音不触发")
                    return
                }

                // ⑤ 手动静音抑制：刚刚按过音量键，或系统界面（音量条/控制中心/电源菜单）刚出现
                if (AppPrefs.isManualGuardEnabled(context)) {
                    if (now - lastVolumeKeyTime < MANUAL_KEY_WINDOW_MS) {
                        lastRingerMode = newMode
                        addEvent("检测到音量键操作，判定为手动，忽略")
                        return
                    }
                    if (now - lastSystemUiWindowTime < MANUAL_UI_WINDOW_MS) {
                        lastRingerMode = newMode
                        addEvent("检测到系统界面(${lastSystemUiPkg})，判定为手动，忽略")
                        return
                    }
                }

                // ⑥ 冷却期内 → 忽略，防止短时间重复触发
                if (now - lastTriggerTime < COOLDOWN_MS) {
                    lastRingerMode = newMode
                    addEvent("冷却期内，忽略")
                    return
                }

                // ⑦ 确认触发 → 还原到触发前的铃声模式 + 启动目标
                lastTriggerTime = now
                val restoreTo = if (lastRingerMode == AudioManager.RINGER_MODE_SILENT) {
                    AudioManager.RINGER_MODE_NORMAL
                } else {
                    lastRingerMode
                }
                addEvent("触发！还原为 ${modeName(restoreTo)}")

                restoreRingerMode(restoreTo)
                lastRingerMode = audioManager.ringerMode
                launchTarget()
            }
        }

        val filter = IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(ringerReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(ringerReceiver, filter)
        }
    }

    /** 诊断用：观察免打扰/静音模式是否被系统改动（只记录，不参与触发） */
    private fun registerZenReceiver() {
        zenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                addEvent("勿扰状态变化: filter=${nm.currentInterruptionFilter}")
            }
        }
        val filter = IntentFilter("android.app.action.INTERRUPTION_FILTER_CHANGED")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(zenReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(zenReceiver, filter)
        }
    }

    private fun unregisterZenReceiver() {
        zenReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
        zenReceiver = null
    }

    /**
     * 把铃声模式还原为触发前的状态
     */
    private fun restoreRingerMode(mode: Int) {
        isSelfReverting = true
        try {
            audioManager.ringerMode = mode
            addEvent("铃声已还原为 ${modeName(mode)}")
        } catch (e: Exception) {
            isSelfReverting = false
            addEvent("还原铃声失败: ${e.javaClass.simpleName} ${e.message}")
        }
    }

    // ═══════════════════════════════════════════════════════════
    // 启动目标：读取用户自定义的 URL Scheme
    // ═══════════════════════════════════════════════════════════

    private fun launchTarget() {
        val target = AppPrefs.getTargetUri(this)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        // 小米后台弹出界面未允许时，startActivity 不抛异常，但请求会被系统静默拦截
        val popup = PermissionChecks.backgroundPopup(this)
        if (popup.level == PermissionChecks.Level.BAD || popup.level == PermissionChecks.Level.WARN) {
            addEvent("权限检查：后台弹出界面 ${popup.text}，跳转可能被系统拦截")
        }
        try {
            startActivity(intent)
            addEvent("已发出启动请求: $target")
        } catch (e: Exception) {
            addEvent("启动失败: ${e.javaClass.simpleName} ${e.message}")
            return
        }
        // 设备未锁屏时，等一小会儿确认目标窗口是否真的出现
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isDeviceLocked == true) return
        pendingLaunchAt = System.currentTimeMillis()
        pendingLaunchTarget = target
        mainHandler.removeCallbacks(launchVerifyRunnable)
        mainHandler.postDelayed(launchVerifyRunnable, LAUNCH_VERIFY_MS)
    }

    private fun unregisterRingerReceiver() {
        ringerReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
        ringerReceiver = null
    }
}
