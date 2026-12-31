package com.zmx.liquidxposed

import android.content.ContentProvider
import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import io.github.libxposed.api.XposedModule
import java.util.Locale

/**
 * ColorOS 时钟（com.coloros.alarmclock 14.4.2）Hook。
 *
 * 拦截 ClockProvider 继承的 ContentProvider.call：
 * 收到模块/OPPO 健康进程通过 ContentResolver.call 发来的 CREATE_ALARM 时，
 * 调用时钟内部 AlarmUtils（e4.x0.c）与 Alarm 模型（e4.w.b）创建并启用闹钟。
 */
internal object ClockAlarmHook {
    private const val TAG = "OppoHealthTool"
    private const val CLOCK_PROVIDER = "com.oplus.alarmclock.provider.ClockProvider"
    private const val MODEL_CLASS = "e4.w"
    private const val ALARM_UTILS_CLASS = "e4.x0"

    fun install(module: XposedModule, cl: ClassLoader, log: (String) -> Unit) {
        try {
            val callMethod = ContentProvider::class.java.getDeclaredMethod(
                "call",
                String::class.java,
                String::class.java,
                Bundle::class.java
            )
            module.hook(callMethod).intercept { chain ->
                val self = chain.thisObject
                val method = chain.getArg(0) as? String
                if (self is ContentProvider &&
                    self.javaClass.name == CLOCK_PROVIDER &&
                    method == ClockAlarmBridge.METHOD_CREATE_ALARM
                ) {
                    val ctx = self.context
                    if (ctx == null) {
                        return@intercept Bundle().apply {
                            putBoolean(ClockAlarmBridge.KEY_OK, false)
                            putLong(ClockAlarmBridge.KEY_ALARM_ID, 0L)
                        }
                    }
                    ScopeRestartHook.register(ctx.applicationContext ?: ctx)
                    val extras = chain.getArg(2) as? Bundle
                    val hour = extras?.getInt(ClockAlarmBridge.KEY_HOUR, 7) ?: 7
                    val minute = extras?.getInt(ClockAlarmBridge.KEY_MINUTE, 0) ?: 0
                    val label = extras?.getString(ClockAlarmBridge.KEY_LABEL) ?: "睡眠唤醒"
                    return@intercept try {
                        val alarmId = createAlarm(ctx, cl, hour, minute, label)
                        log("wake alarm created by provider call: id=$alarmId time=${String.format(Locale.CHINA, "%02d:%02d", hour, minute)}")
                        Bundle().apply {
                            putBoolean(ClockAlarmBridge.KEY_OK, alarmId > 0L)
                            putLong(ClockAlarmBridge.KEY_ALARM_ID, alarmId)
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "clock create alarm failed", t)
                        log("clock create alarm failed: $t")
                        Bundle().apply {
                            putBoolean(ClockAlarmBridge.KEY_OK, false)
                            putLong(ClockAlarmBridge.KEY_ALARM_ID, 0L)
                        }
                    }
                }
                chain.proceed()
            }
            log("hooked ContentProvider.call for $CLOCK_PROVIDER")
        } catch (t: Throwable) {
            log("hook ContentProvider.call failed: $t")
        }
    }

    /** 调用时钟内部 API 创建并启用一个闹钟，返回数据库 id。 */
    private fun createAlarm(context: Context, cl: ClassLoader, hour: Int, minute: Int, label: String): Long {
        val modelClass = Class.forName(MODEL_CLASS, false, cl)
        val ringtoneUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val ringName = try {
            RingtoneManager.getRingtone(context, ringtoneUri)?.getTitle(context) ?: "默认铃声"
        } catch (_: Throwable) {
            "默认铃声"
        }
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val volume = audio?.getStreamVolume(AudioManager.STREAM_ALARM)?.takeIf { it > 0 } ?: 5

        // e4.w.b(boolean enabled, int hour, int minutes, int daysofweek, int alerttype,
        //         String message, Uri alert, String ringName, int ringNum,
        //         int deleteAfterUse, int vibrate, int snoozeTime)
        val builder = modelClass.getMethod(
            "b",
            Boolean::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            String::class.java,
            Uri::class.java,
            String::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        ).apply { isAccessible = true }
        val alarm = builder.invoke(
            null,
            true,             // enabled
            hour,             // hour
            minute,           // minutes
            0,                // daysofweek = 仅一次
            2,                // alerttype = 铃声 + 震动
            label,            // message
            ringtoneUri,      // alert
            ringName,         // ringName
            volume,           // ringNum/volume 复用为当前闹钟音量
            1,                // deleteAfterUse（与系统 SET_ALARM 一致）
            0,                // vibrate
            0                 // snoozeTime
        )

        val utilsClass = Class.forName(ALARM_UTILS_CLASS, false, cl)
        val addMethod = utilsClass.getMethod(
            "c",
            Context::class.java,
            modelClass,
            Boolean::class.javaPrimitiveType
        ).apply { isAccessible = true }
        return (addMethod.invoke(null, context, alarm, true) as? Long) ?: 0L
    }
}
