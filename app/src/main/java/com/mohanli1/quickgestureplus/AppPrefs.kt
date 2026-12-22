package com.mohanli1.quickgestureplus

import android.content.Context

/**
 * 全局配置：所有可持久化设置集中在这里，
 * 服务端与界面端读写同一份 SharedPreferences，避免键名分散。
 */
object AppPrefs {

    const val DEFAULT_TARGET = "likejz://ai-scan"

    private const val PREFS_NAME = "backtap_config"
    const val KEY_MONITORING = "monitoring"
    const val KEY_TRIGGER_VIBRATE = "trigger_vibrate_v2"
    const val KEY_TARGET_URI = "target_uri"
    const val KEY_GUARD_ENABLED = "guard_enabled"
    const val KEY_GUARD_MODE = "guard_mode"
    const val KEY_MANUAL_GUARD = "manual_guard"
    const val KEY_TRIGGER_MODE = "trigger_mode"
    const val KEY_HIDE_RECENTS = "hide_recents"

    // 触发方式：静音/振动铃声广播触发；或背部轻敲「打开应用」直接静默执行
    const val MODE_RINGER = "ringer"
    const val MODE_LAUNCHER = "launcher"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ── 监听开关 ──
    fun isMonitoring(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MONITORING, true)

    fun setMonitoring(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MONITORING, enabled).apply()
    }

    // ── 兼容模式：变成振动也算触发 ──
    fun isVibrateTriggerEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TRIGGER_VIBRATE, true)

    fun setVibrateTriggerEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TRIGGER_VIBRATE, enabled).apply()
    }

    // ── 手动静音误触抑制（音量键 / 系统界面操作不算触发） ──
    fun isManualGuardEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MANUAL_GUARD, true)

    fun setManualGuardEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MANUAL_GUARD, enabled).apply()
    }

    // ── 触发方式 ──
    fun getTriggerMode(context: Context): String =
        prefs(context).getString(KEY_TRIGGER_MODE, MODE_RINGER) ?: MODE_RINGER

    fun setTriggerMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_TRIGGER_MODE, mode).apply()
    }

    // ── 多任务界面隐藏 ──
    fun isHideRecentsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HIDE_RECENTS, true)

    fun setHideRecentsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HIDE_RECENTS, enabled).apply()
    }

    // ── 跳转目标 ──
    fun getTargetUri(context: Context): String {
        val value = prefs(context).getString(KEY_TARGET_URI, DEFAULT_TARGET)?.trim()
        return if (value.isNullOrEmpty()) DEFAULT_TARGET else value
    }

    fun setTargetUri(context: Context, uri: String) {
        prefs(context).edit().putString(KEY_TARGET_URI, uri.trim()).apply()
    }

    // ── 后台守护 ──
    fun isGuardEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GUARD_ENABLED, false)

    fun setGuardEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GUARD_ENABLED, enabled).apply()
    }

    fun getGuardMode(context: Context): String =
        prefs(context).getString(KEY_GUARD_MODE, "") ?: ""

    fun setGuardMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_GUARD_MODE, mode).apply()
    }
}
