package com.zmx.liquidxposed

import android.content.Context
import android.content.Intent

/**
 * 模块 App 与目标进程（OPPO 健康）之间的功能配置实时同步通道。
 *
 * LSPosed 的 remote preferences 在目标进程内是启动时的只读快照，且目标进程常驻时不会刷新；
 * 因此模块内修改开关/时长后，额外通过显式广播（含 sticky，便于新注册的接收器立刻拿到最新状态）
 * 通知目标进程中的 Hook 实时更新配置。
 */
object ModuleState {
    const val ACTION_STATE_CHANGED = "com.oppohealth.tool.action.STATE_CHANGED"
    const val EXTRA_WRIST_TEMP = "wrist_temp"
    const val EXTRA_WAKE_ENABLED = "wake_enabled"
    const val EXTRA_SLEEP_MODE_ALARM = "sleep_mode_alarm"
    const val EXTRA_WAKE_MINUTES = "wake_minutes"
    const val EXTRA_SNORE_ENABLED = "snore_enabled"
    const val EXTRA_SNORE_SLEEP_MODE = "snore_sleep_mode"
    const val ACTION_STATUS_REQUEST = "com.oppohealth.tool.action.STATUS_REQUEST"
    const val ACTION_STATUS_CHANGED = "com.oppohealth.tool.action.STATUS_CHANGED"
    const val EXTRA_SLEEP_KNOWN = "sleep_known"
    const val EXTRA_SLEEPING = "sleeping"
    const val EXTRA_WRIST_CURRENT = "wrist_current"
    const val EXTRA_WRIST_BASE = "wrist_base"
    const val EXTRA_WRIST_DATE = "wrist_date"
    const val EXTRA_UPDATED_AT = "updated_at"
    const val TARGET_PACKAGE = "com.heytap.health"

    fun requestStatus(context: Context) {
        try {
            context.sendBroadcast(
                Intent(ACTION_STATUS_REQUEST).setPackage(TARGET_PACKAGE)
            )
        } catch (_: Throwable) {
        }
    }

    fun broadcastState(
        context: Context,
        wristTemp: Boolean,
        wakeEnabled: Boolean,
        sleepModeAlarm: Boolean,
        wakeMinutes: Int,
        snoreEnabled: Boolean = false,
        snoreSleepMode: Boolean = false
    ) {
        val intent = Intent(ACTION_STATE_CHANGED)
            .setPackage(TARGET_PACKAGE)
            .putExtra(EXTRA_WRIST_TEMP, wristTemp)
            .putExtra(EXTRA_WAKE_ENABLED, wakeEnabled)
            .putExtra(EXTRA_SLEEP_MODE_ALARM, sleepModeAlarm)
            .putExtra(EXTRA_WAKE_MINUTES, wakeMinutes)
            .putExtra(EXTRA_SNORE_ENABLED, snoreEnabled)
            .putExtra(EXTRA_SNORE_SLEEP_MODE, snoreSleepMode)
        try {
            context.sendStickyBroadcast(intent)
        } catch (_: Throwable) {
        }
        try {
            context.sendBroadcast(intent)
        } catch (_: Throwable) {
        }
    }

    fun broadcastWristTemp(context: Context, enabled: Boolean) {
        val prefs = AppPrefs.get(context)
        broadcastState(
            context,
            wristTemp = enabled,
            wakeEnabled = prefs.getBoolean(AppPrefs.KEY_WAKE_ENABLED, true),
            sleepModeAlarm = prefs.getBoolean(AppPrefs.KEY_SLEEP_MODE_ALARM, false),
            wakeMinutes = prefs.getInt(AppPrefs.KEY_WAKE_MINUTES, AppPrefs.DEFAULT_WAKE_MINUTES),
            snoreEnabled = prefs.getBoolean(AppPrefs.KEY_SNORE_ENABLED, false),
            snoreSleepMode = prefs.getBoolean(AppPrefs.KEY_SNORE_SLEEP_MODE, false)
        )
    }
}
