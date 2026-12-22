package com.mohanli1.quickgestureplus

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 入口 Activity 有两种行为：
 *  1. 静默跳转：从桌面图标、背部轻敲「打开应用」或外部 `hycustomjump://jump` 启动时，
 *     不显示任何界面，直接执行跳转目标并结束（首次安装后的第一次启动除外）。
 *  2. 设置界面：点常驻通知、长按图标选「打开设置」、或外部 `hycustomjump://open` 启动时显示。
 */
class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_OPEN_UI = "com.mohanli1.quickgestureplus.action.OPEN_UI"
        const val EXTRA_OPEN_UI = "open_ui"
        private const val KEY_UI_ONCE = "ui_opened_once"
        private const val PREFS = "backtap_config"

        private fun isUiIntent(intent: Intent?): Boolean {
            if (intent == null) return false
            if (intent.action == ACTION_OPEN_UI) return true
            if (intent.getBooleanExtra(EXTRA_OPEN_UI, false)) return true
            if (intent.action == Intent.ACTION_VIEW) {
                val host = intent.data?.host?.lowercase()
                if (host == "open" || host == "settings") return true
            }
            return false
        }

        /** hycustomjump://jump：任何模式下都表示「立即静默跳转」 */
        private fun isExplicitJump(intent: Intent?): Boolean =
            intent?.action == Intent.ACTION_VIEW &&
                    intent.data?.scheme == "hycustomjump" &&
                    intent.data?.host?.lowercase() == "jump"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EventLog.init(applicationContext)

        // 多任务界面隐藏：在最近任务列表里不显示本应用
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.appTasks.firstOrNull()?.setExcludeFromRecents(AppPrefs.isHideRecentsEnabled(this))
        } catch (_: Throwable) {
        }

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val firstRun = !prefs.getBoolean(KEY_UI_ONCE, false)

        // 是否显示设置界面：
        //  · 显式要求打开界面 / 首次启动 → 显示
        //  · 「打开应用跳转」模式：桌面图标、背部轻敲「打开应用」、外部启动一律静默跳转
        //  · 「静音触发」模式：桌面图标打开设置界面；仅 hycustomjump://jump 静默跳转
        val launcherMode = AppPrefs.getTriggerMode(this) == AppPrefs.MODE_LAUNCHER
        val showUi = isUiIntent(intent) || firstRun ||
                (!launcherMode && !isExplicitJump(intent))

        if (!showUi) {
            performJump()
            return
        }
        prefs.edit().putBoolean(KEY_UI_ONCE, true).apply()

        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            MiuixTheme(
                colors = if (dark) darkColorScheme() else lightColorScheme()
            ) {
                HomeScreen()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // 界面已存在时再次从桌面图标/外部触发：仅「打开应用」模式或显式 jump 才静默跳转
        val launcherMode = AppPrefs.getTriggerMode(this) == AppPrefs.MODE_LAUNCHER
        if (isExplicitJump(intent) || (launcherMode && !isUiIntent(intent))) performJump()
    }

    /** 静默执行快捷指令：打开设置里保存的 URL Scheme，然后立即结束，不显示自身界面 */
    private fun performJump() {
        val target = AppPrefs.getTargetUri(this)
        val launch = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(launch)
        } catch (e: Exception) {
            Toast.makeText(this, "无法打开 $target", Toast.LENGTH_SHORT).show()
            EventLog.add("静默跳转失败: ${e.javaClass.simpleName} ${e.message}")
        }
        finish()
        overridePendingTransition(0, 0)
    }
}
