package com.mohanli1.quickgestureplus

import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process
import androidx.core.app.NotificationManagerCompat

/**
 * 权限状态检查：用于「保活 → 权限检查」卡片，以及触发跳转时判断是否可能被系统拦截。
 * 所有查询都只读取本应用自身的状态，不需要额外权限。
 */
object PermissionChecks {

    enum class Level { OK, WARN, BAD, NA }

    data class Item(val level: Level, val text: String)

    data class Snapshot(
        val backgroundPopup: Item,
        val dnd: Item,
        val battery: Item,
        val notifications: Item
    )

    /** MIUI / HyperOS 的后台弹出界面 AppOps（标准 Android 没有该 op） */
    private const val OP_BACKGROUND_START_ACTIVITY = "android:background_start_activity"

    /** 系统框架里存在 miui.os.Build 才认为是 MIUI / HyperOS */
    val isMiui: Boolean by lazy {
        try {
            Class.forName("miui.os.Build")
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** 后台弹出界面：未允许时，后台调用 startActivity 不会抛异常，但会被系统静默拦截 */
    fun backgroundPopup(ctx: Context): Item {
        if (!isMiui) return Item(Level.NA, "非小米系统 · 不适用")
        return try {
            val aom = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                aom.unsafeCheckOpNoThrow(
                    OP_BACKGROUND_START_ACTIVITY, Process.myUid(), ctx.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                aom.checkOpNoThrow(
                    OP_BACKGROUND_START_ACTIVITY, Process.myUid(), ctx.packageName
                )
            }
            when (mode) {
                AppOpsManager.MODE_ALLOWED -> Item(Level.OK, "已允许")
                AppOpsManager.MODE_DEFAULT -> Item(Level.WARN, "未设置（建议设为允许）")
                else -> Item(Level.BAD, "未允许")
            }
        } catch (_: Throwable) {
            Item(Level.NA, "无法查询")
        }
    }

    /** 勿扰权限：还原铃声（setRingerMode）需要 */
    fun dnd(ctx: Context): Item {
        return try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.isNotificationPolicyAccessGranted) Item(Level.OK, "已授予")
            else Item(Level.BAD, "未授予")
        } catch (_: Throwable) {
            Item(Level.NA, "无法查询")
        }
    }

    /** 电池优化白名单：未忽略时后台进程可能被冻结、收不到铃声广播 */
    fun battery(ctx: Context): Item {
        return try {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
                Item(Level.OK, "已忽略（无限制）")
            } else {
                Item(Level.WARN, "未忽略（可能被冻结）")
            }
        } catch (_: Throwable) {
            Item(Level.NA, "无法查询")
        }
    }

    /** 通知权限：常驻通知与暂停/恢复按钮需要 */
    fun notifications(ctx: Context): Item {
        return try {
            if (NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
                Item(Level.OK, "已开启")
            } else {
                Item(Level.WARN, "未开启（通知栏不可见）")
            }
        } catch (_: Throwable) {
            Item(Level.NA, "无法查询")
        }
    }

    fun snapshot(ctx: Context): Snapshot = Snapshot(
        backgroundPopup = backgroundPopup(ctx),
        dnd = dnd(ctx),
        battery = battery(ctx),
        notifications = notifications(ctx)
    )
}
