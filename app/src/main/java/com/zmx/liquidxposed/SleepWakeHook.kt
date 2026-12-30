package com.zmx.liquidxposed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import io.github.libxposed.api.XposedModule
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 「定时唤醒」与「定时睡眠闹钟」：都直接 Hook OPPO 健康自身的状态事件。
 *
 * 1) 定时唤醒（默认）：Hook WatchSleepState 内部广播接收器
 *    - action_broadcast_device_fall_asleep 检测到入睡 → 按「当前时间 - 10 分钟 + 时长」创建唤醒闹钟
 *
 * 2) 定时睡眠闹钟：Hook SleepModeManager.c(SleepModelSettings)
 *    - 手表睡眠模式消息 startNow=true（见日志 On receive sleep mode msg）→ 按「当前时间 + 时长」创建闹钟
 *    - startNow=false 退出睡眠模式 → 重置睡眠模式会话
 *
 * 两个功能互斥；同一个睡眠/睡眠模式会话只创建一个闹钟。
 */
internal object SleepWakeHook {
    private const val TAG = "OppoHealthTool"
    private const val WAKE_PREFS = "oppohealthtool_wake"
    private const val KEY_LAST_TARGET_AT = "last_target_at"
    private const val KEY_LAST_SLEEP_AT = "last_sleep_event_at"
    private const val KEY_HANDLED = "session_handled"
    private const val KEY_SM_HANDLED = "sleep_mode_handled"
    private const val KEY_SM_TARGET_AT = "sleep_mode_target_at"
    private const val KEY_SM_START_AT = "sleep_mode_start_at"
    private const val KEY_SNORE_HANDLED = "snore_session_handled"
    private const val KEY_SNORE_START_AT = "snore_last_start_at"
    private const val KEY_SNORE_SM_HANDLED = "snore_sm_handled"
    private const val KEY_SNORE_SM_START_AT = "snore_sm_start_at"
    private const val LEAD_MS = 10 * 60 * 1000L // 睡眠状态检测确认延迟约 10 分钟
    private const val ALARM_LABEL = "睡眠唤醒"
    private const val SLEEP_MODE_ALARM_LABEL = "睡眠唤醒"

    private const val WATCH_SLEEP_RECEIVER =
        "com.heytap.health.base.oplus.power.WatchSleepState\$createBroadcastReceiver\$1"
    private const val ACTION_FALL_ASLEEP = "action_broadcast_device_fall_asleep"
    private const val ACTION_SLEEP_WAKEUP = "action_broadcast_device_sleep_wakeup"
    private const val SLEEP_MODE_MANAGER = "com.heytap.device.sleep.o"
    private const val SLEEP_MODEL_SETTINGS = "com.heytap.databaseengine.model.SleepModelSettings"

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    @Volatile private var wakeEnabled = true
    @Volatile private var sleepModeAlarm = false
    @Volatile private var wakeMinutes = 450
    @Volatile private var snoreEnabled = false
    @Volatile private var snoreSleepMode = false
    @Volatile private var configStarted = false
    private var targetClassLoader: ClassLoader? = null
    private var logFn: (String) -> Unit = {}
    private var initialEnabled: () -> Boolean = { true }
    private var initialSleepModeEnabled: () -> Boolean = { false }
    private var initialMinutes: () -> Int = { 450 }
    private var initialSnoreEnabled: () -> Boolean = { false }
    private var initialSnoreSleepMode: () -> Boolean = { false }
    private val lock = Any()

    private fun log(msg: String) {
        try { logFn(msg) } catch (_: Throwable) {}
    }

    fun install(
        module: XposedModule,
        cl: ClassLoader,
        isEnabled: () -> Boolean,
        isSleepModeEnabled: () -> Boolean,
        getMinutes: () -> Int,
        isSnoreEnabled: () -> Boolean = { false },
        isSnoreSleepModeEnabled: () -> Boolean = { false },
        log: (String) -> Unit
    ) {
        logFn = log
        initialEnabled = isEnabled
        initialSleepModeEnabled = isSleepModeEnabled
        initialMinutes = getMinutes
        initialSnoreEnabled = isSnoreEnabled
        initialSnoreSleepMode = isSnoreSleepModeEnabled
        targetClassLoader = cl

        // 定时唤醒：OPPO 健康自身的手表睡眠状态广播接收器
        try {
            val receiverClass = Class.forName(WATCH_SLEEP_RECEIVER, false, cl)
            val onReceive = receiverClass.getDeclaredMethod(
                "onReceive",
                Context::class.java,
                Intent::class.java
            )
            module.hook(onReceive).intercept { chain ->
                val result = chain.proceed()
                try {
                    val context = chain.getArg(0) as? Context
                    val intent = chain.getArg(1) as? Intent
                    when (intent?.action) {
                        ACTION_FALL_ASLEEP -> context?.let { onFallAsleep(it) }
                        ACTION_SLEEP_WAKEUP -> context?.let { onWakeUp(it) }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "sleep wake event handling failed", t)
                    log("sleep wake event handling failed: $t")
                }
                result
            }
            log("hooked OPPO Health WatchSleepState receiver (onReceive)")
        } catch (t: Throwable) {
            log("hook WatchSleepState receiver failed: $t")
        }

        // 定时睡眠闹钟：OPPO 健康 SleepModeManager 处理手表睡眠模式消息
        try {
            val managerClass = Class.forName(SLEEP_MODE_MANAGER, false, cl)
            val method = managerClass.declaredMethods.firstOrNull { m ->
                m.name == "c" && m.parameterTypes.size == 1 &&
                    m.parameterTypes[0].name == SLEEP_MODEL_SETTINGS
            } ?: throw NoSuchMethodException("SleepModeManager.c(SleepModelSettings)")
            module.hook(method).intercept { chain ->
                try {
                    val setting = chain.getArg(0)
                    val startNow = setting?.javaClass?.getMethod("isStartNow")
                        ?.invoke(setting) as? Boolean ?: false
                    val ctx = resolveContext(cl)
                    if (ctx != null) {
                        onSleepModeChanged(ctx, startNow)
                    } else {
                        log("sleep mode event ignored: context unavailable")
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "sleep mode event handling failed", t)
                    log("sleep mode event handling failed: $t")
                }
                chain.proceed()
            }
            log("hooked OPPO Health SleepModeManager.c(SleepModelSettings)")
        } catch (t: Throwable) {
            log("hook SleepModeManager failed: $t")
        }
    }

    /** 首次收到事件时初始化配置，并注册模块 App 的实时配置广播（sticky 广播可立即拿到最新设置） */
    private fun ensureConfig(context: Context) {
        if (configStarted) return
        synchronized(lock) {
            if (configStarted) return
            val app = context.applicationContext ?: context
            appContext = app
            val sp = app.getSharedPreferences(WAKE_PREFS, Context.MODE_PRIVATE)
            prefs = sp

            wakeEnabled = try { initialEnabled() } catch (_: Throwable) { true }
            sleepModeAlarm = try { initialSleepModeEnabled() } catch (_: Throwable) { false }
            wakeMinutes = try { initialMinutes() } catch (_: Throwable) { 450 }
            snoreEnabled = try { initialSnoreEnabled() } catch (_: Throwable) { false }
            snoreSleepMode = try { initialSnoreSleepMode() } catch (_: Throwable) { false }

            try {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(c: Context?, intent: Intent?) {
                        intent ?: return
                        var changed = false
                        if (intent.hasExtra(ModuleState.EXTRA_WAKE_ENABLED)) {
                            wakeEnabled = intent.getBooleanExtra(ModuleState.EXTRA_WAKE_ENABLED, true)
                            changed = true
                        }
                        if (intent.hasExtra(ModuleState.EXTRA_SLEEP_MODE_ALARM)) {
                            sleepModeAlarm = intent.getBooleanExtra(ModuleState.EXTRA_SLEEP_MODE_ALARM, false)
                            changed = true
                        }
                        if (intent.hasExtra(ModuleState.EXTRA_WAKE_MINUTES)) {
                            wakeMinutes = intent.getIntExtra(ModuleState.EXTRA_WAKE_MINUTES, 450)
                            changed = true
                        }
                        if (intent.hasExtra(ModuleState.EXTRA_SNORE_ENABLED)) {
                            snoreEnabled = intent.getBooleanExtra(ModuleState.EXTRA_SNORE_ENABLED, false)
                            changed = true
                        }
                        if (intent.hasExtra(ModuleState.EXTRA_SNORE_SLEEP_MODE)) {
                            snoreSleepMode = intent.getBooleanExtra(ModuleState.EXTRA_SNORE_SLEEP_MODE, false)
                            changed = true
                        }
                        if (changed) {
                            log(
                                "timed alarm config updated: wake=$wakeEnabled, " +
                                    "sleepMode=$sleepModeAlarm, duration=${wakeMinutes}min, " +
                                    "snore=$snoreEnabled, snoreSleepMode=$snoreSleepMode"
                            )
                        }
                    }
                }
                val filter = IntentFilter(ModuleState.ACTION_STATE_CHANGED)
                val sticky: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                    app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    app.registerReceiver(receiver, filter)
                }
                if (sticky != null) {
                    if (sticky.hasExtra(ModuleState.EXTRA_WAKE_ENABLED)) {
                        wakeEnabled = sticky.getBooleanExtra(ModuleState.EXTRA_WAKE_ENABLED, wakeEnabled)
                    }
                    if (sticky.hasExtra(ModuleState.EXTRA_SLEEP_MODE_ALARM)) {
                        sleepModeAlarm = sticky.getBooleanExtra(ModuleState.EXTRA_SLEEP_MODE_ALARM, sleepModeAlarm)
                    }
                    if (sticky.hasExtra(ModuleState.EXTRA_WAKE_MINUTES)) {
                        wakeMinutes = sticky.getIntExtra(ModuleState.EXTRA_WAKE_MINUTES, wakeMinutes)
                    }
                    if (sticky.hasExtra(ModuleState.EXTRA_SNORE_ENABLED)) {
                        snoreEnabled = sticky.getBooleanExtra(ModuleState.EXTRA_SNORE_ENABLED, snoreEnabled)
                    }
                    if (sticky.hasExtra(ModuleState.EXTRA_SNORE_SLEEP_MODE)) {
                        snoreSleepMode = sticky.getBooleanExtra(ModuleState.EXTRA_SNORE_SLEEP_MODE, snoreSleepMode)
                    }
                }
            } catch (t: Throwable) {
                log("timed alarm state receiver register failed: $t")
            }

            configStarted = true
            log(
                "sleep hook ready: wake=$wakeEnabled, sleepMode=$sleepModeAlarm, " +
                    "duration=${wakeMinutes}min, snore=$snoreEnabled, snoreSleepMode=$snoreSleepMode"
            )
        }
    }

    /** 定时唤醒 / 自动检测鼾声：OPPO 健康 WatchSleepState 收到「设备入睡」广播 */
    private fun onFallAsleep(context: Context) {
        ensureConfig(context)
        val ctx = appContext ?: context
        val sp = prefs ?: return
        synchronized(lock) {
            val now = System.currentTimeMillis()
            log(
                "OPPO Health reported fall asleep (wakeEnabled=$wakeEnabled, " +
                    "sleepMode=$sleepModeAlarm, duration=${wakeMinutes}min, " +
                    "snoreEnabled=$snoreEnabled, snoreSleepMode=$snoreSleepMode)"
            )
            if (!wakeEnabled || sleepModeAlarm) {
                log("wake alarm skipped: wake feature disabled or sleep mode alarm active")
            } else {
                val lastTargetAt = sp.getLong(KEY_LAST_TARGET_AT, 0L)
                val lastSleepAt = sp.getLong(KEY_LAST_SLEEP_AT, 0L)
                if (sp.getBoolean(KEY_HANDLED, false) && now < lastTargetAt && now - lastSleepAt < 12 * 3600_000L) {
                    log("wake alarm skipped: same sleep session already handled, target=${fmtDateTime(lastTargetAt)}")
                } else {
                    val estSleepMs = now - LEAD_MS
                    val durationMin = wakeMinutes.coerceIn(1, 24 * 60)
                    val targetMs = estSleepMs + durationMin * 60_000L
                    if (targetMs <= now) {
                        log("wake alarm skipped: target already passed ${fmtDateTime(targetMs)}")
                    } else {
                        createAndRecord(ctx, sp, targetMs, durationMin, KEY_HANDLED, KEY_LAST_TARGET_AT, KEY_LAST_SLEEP_AT, ALARM_LABEL, estSleepMs)
                    }
                }
            }
            if (snoreEnabled && !snoreSleepMode) {
                startSnoreSession(ctx, sp, now, KEY_SNORE_HANDLED, KEY_SNORE_START_AT, "sleep_state")
            } else {
                log("snore monitor skipped: sleep-state snore scheme disabled")
            }
        }
    }

    /** 定时睡眠闹钟 / 自动检测鼾声方案2：OPPO 健康 SleepModeManager 处理手表睡眠模式消息 */
    private fun onSleepModeChanged(context: Context, startNow: Boolean) {
        ensureConfig(context)
        val ctx = appContext ?: context
        val sp = prefs ?: return
        synchronized(lock) {
            val now = System.currentTimeMillis()
            if (!startNow) {
                sp.edit()
                    .putBoolean(KEY_SM_HANDLED, false)
                    .putBoolean(KEY_SNORE_SM_HANDLED, false)
                    .commit()
                log("OPPO Health sleep mode exited")
                return
            }
            log(
                "OPPO Health sleep mode entered (sleepModeAlarm=$sleepModeAlarm, " +
                    "wakeEnabled=$wakeEnabled, duration=${wakeMinutes}min, " +
                    "snoreSleepMode=$snoreSleepMode)"
            )
            if (!sleepModeAlarm) {
                log("sleep mode alarm skipped: feature disabled")
            } else {
                val lastTargetAt = sp.getLong(KEY_SM_TARGET_AT, 0L)
                val lastStartAt = sp.getLong(KEY_SM_START_AT, 0L)
                if (sp.getBoolean(KEY_SM_HANDLED, false) && now < lastTargetAt && now - lastStartAt < 12 * 3600_000L) {
                    log("sleep mode alarm skipped: same sleep mode session already handled, target=${fmtDateTime(lastTargetAt)}")
                } else {
                    val durationMin = wakeMinutes.coerceIn(1, 24 * 60)
                    val targetMs = now + durationMin * 60_000L
                    createAndRecord(ctx, sp, targetMs, durationMin, KEY_SM_HANDLED, KEY_SM_TARGET_AT, KEY_SM_START_AT, SLEEP_MODE_ALARM_LABEL, now)
                }
            }
            if (snoreSleepMode) {
                startSnoreSession(ctx, sp, now, KEY_SNORE_SM_HANDLED, KEY_SNORE_SM_START_AT, "sleep_mode")
            } else {
                log("snore monitor skipped: sleep-mode snore scheme disabled")
            }
        }
    }

    private fun startSnoreSession(
        context: Context,
        sp: SharedPreferences,
        now: Long,
        keyHandled: String,
        keyStartAt: String,
        label: String
    ) {
        val lastStartAt = sp.getLong(keyStartAt, 0L)
        if (sp.getBoolean(keyHandled, false) && now - lastStartAt < 12 * 3600_000L) {
            log("snore monitor skipped: same session already handled, started=${fmtDateTime(lastStartAt)}")
            return
        }
        if (startSnoreRecording(context)) {
            sp.edit()
                .putBoolean(keyHandled, true)
                .putLong(keyStartAt, now)
                .commit()
            log("snore monitor auto-started [$label]")
        } else {
            log("snore monitor auto-start failed [$label]")
        }
    }

    /** 调起 OPPO 健康自身的手机监测鼾声（等价于在鼾声页面点击开启监测） */
    private fun startSnoreRecording(context: Context): Boolean {
        val cl = targetClassLoader
        if (cl != null) {
            try {
                val helper = Class.forName("n20.c", false, cl)
                val start = helper.getDeclaredMethod(
                    "b",
                    Boolean::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType
                )
                start.isAccessible = true
                start.invoke(null, true, true)
                log("snore recording requested via OPPO helper (n20.c.b)")
                return true
            } catch (t: Throwable) {
                log("snore helper unavailable: $t")
            }
        }
        try {
            val intent = Intent()
                .setClassName(context.packageName, "com.heytap.health.sleep.audio.service.AudioRecordService2")
                .putExtra("AUDIO_RECORD_KEY", 0)
                .putExtra("KEY_START_ALARM", true)
                .putExtra("KEY_FROM_WEB_VIEW", true)
            context.startService(intent)
            log("snore recording requested via AudioRecordService2 intent")
            return true
        } catch (t: Throwable) {
            log("snore service start failed: $t")
        }
        return false
    }

    private fun createAndRecord(
        context: Context,
        sp: SharedPreferences,
        targetMs: Long,
        durationMin: Int,
        keyHandled: String,
        keyTarget: String,
        keyStart: String,
        label: String,
        startMs: Long
    ) {
        val cal = Calendar.getInstance().apply { timeInMillis = targetMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val id = ClockAlarmBridge.createAlarm(context, hour, minute, label) { msg -> log(msg) }
        if (id > 0L) {
            sp.edit()
                .putBoolean(keyHandled, true)
                .putLong(keyTarget, targetMs)
                .putLong(keyStart, System.currentTimeMillis())
                .commit()
            log(
                "alarm created [$label]: id=$id, alarm=${fmtDateTime(targetMs)}, " +
                    "start=${fmtDateTime(startMs)}, duration=${durationMin}min"
            )
        } else {
            log("alarm create failed [$label] (clock provider call returned 0)")
        }
    }

    /** OPPO 健康 WatchSleepState 收到「设备醒来」广播 */
    private fun onWakeUp(context: Context) {
        ensureConfig(context)
        val sp = prefs ?: return
        synchronized(lock) {
            sp.edit()
                .putBoolean(KEY_HANDLED, false)
                .putBoolean(KEY_SNORE_HANDLED, false)
                .commit()
            log("OPPO Health reported sleep wakeup")
        }
    }

    /** 从 OPPO 健康的 BaseApplication 静态字段或 ActivityThread 拿应用 Context */
    private fun resolveContext(cl: ClassLoader): Context? {
        try {
            val baseClass = Class.forName("com.heytap.health.base.base.n", false, cl)
            val field = baseClass.getDeclaredField("a").apply { isAccessible = true }
            val value = field.get(null)
            if (value is Context) return value.applicationContext ?: value
        } catch (_: Throwable) {
        }
        try {
            val app = Class.forName("android.app.ActivityThread")
                .getMethod("currentApplication")
                .invoke(null)
            if (app is Context) return app.applicationContext ?: app
        } catch (_: Throwable) {
        }
        return appContext
    }

    private fun fmtDateTime(ms: Long): String =
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(Date(ms))
}
