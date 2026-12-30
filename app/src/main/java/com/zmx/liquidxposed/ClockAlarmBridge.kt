package com.zmx.liquidxposed

import android.content.Context
import android.net.Uri
import android.os.Bundle

/**
 * 模块 App / OPPO 健康进程 → ColorOS 时钟进程的闹钟创建桥。
 *
 * 通过 ContentResolver.call 调用时钟的 ClockProvider（exported，权限 OPPO_COMPONENT_SAFE，OPPO 健康已持有），
 * 时钟进程里的 LSPosed Hook 拦截该 call 并调用时钟内部的新建闹钟/调度逻辑，全程不弹界面、不受后台启动 Activity 限制。
 */
object ClockAlarmBridge {
    const val CLOCK_PACKAGE = "com.coloros.alarmclock"
    const val CLOCK_PROVIDER_URI = "content://com.coloros.alarmclock.alarmclock/alarm"
    const val METHOD_CREATE_ALARM = "com.zmx.liquidxposed.create_alarm"
    const val KEY_HOUR = "hour"
    const val KEY_MINUTE = "minute"
    const val KEY_LABEL = "label"
    const val KEY_ALARM_ID = "alarm_id"
    const val KEY_OK = "ok"

    fun createAlarm(
        context: Context,
        hour: Int,
        minute: Int,
        label: String,
        log: (String) -> Unit = {}
    ): Long {
        val extras = Bundle().apply {
            putInt(KEY_HOUR, hour)
            putInt(KEY_MINUTE, minute)
            putString(KEY_LABEL, label)
        }
        return try {
            val result = context.contentResolver.call(
                Uri.parse(CLOCK_PROVIDER_URI),
                METHOD_CREATE_ALARM,
                null,
                extras
            )
            if (result == null) {
                log("clock provider call returned null (clock hook not loaded or provider unavailable)")
                0L
            } else if (result.getBoolean(KEY_OK, false)) {
                result.getLong(KEY_ALARM_ID, 0L)
            } else {
                log("clock provider call returned ok=false (clock hook did not handle request)")
                0L
            }
        } catch (t: Throwable) {
            log("clock provider call exception: $t")
            0L
        }
    }
}
