package com.zmx.liquidxposed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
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
    private const val KEY_SM_SLEEPING = "sleep_mode_sleeping"
    private const val LEAD_MS = 10 * 60 * 1000L // 睡眠状态检测确认延迟约 10 分钟
    private const val ALARM_LABEL = "睡眠唤醒"
    private const val SLEEP_MODE_ALARM_LABEL = "睡眠唤醒"

    private const val WATCH_SLEEP_RECEIVER =
        "com.heytap.health.base.oplus.power.WatchSleepState\$createBroadcastReceiver\$1"
    private const val ACTION_FALL_ASLEEP = "action_broadcast_device_fall_asleep"
    private const val ACTION_SLEEP_WAKEUP = "action_broadcast_device_sleep_wakeup"
    private const val SLEEP_MODE_MANAGER = "com.heytap.device.sleep.o"
    private const val SLEEP_MODEL_SETTINGS = "com.heytap.databaseengine.model.SleepModelSettings"
    private const val SLEEP_SETTINGS_URI = "content://com.oplus.appplatform.settings/secure"
    private const val KEY_SLEEP_BEGIN_SETTING = "heytap_health_sleep_begin"
    private const val STATE_POLL_INTERVAL_MS = 5_000L

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    @Volatile private var handleEvents = true
    @Volatile private var handleSleepModeEvents = true
    private var stateWatcherStarted = false
    private var lastObservedState: Long? = null
    private var stateReadFailureLogged = false
    @Volatile private var wakeEnabled = true
    @Volatile private var sleepModeAlarm = false
    @Volatile private var wakeMinutes = 450
    @Volatile private var snoreEnabled = false
    @Volatile private var snoreSleepMode = false
    @Volatile private var sleepModeSleeping = false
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
        processName: String = "",
        log: (String) -> Unit
    ) {
        logFn = log
        initialEnabled = isEnabled
        initialSleepModeEnabled = isSleepModeEnabled
        initialMinutes = getMinutes
        initialSnoreEnabled = isSnoreEnabled
        initialSnoreSleepMode = isSnoreSleepModeEnabled
        targetClassLoader = cl
        handleEvents = processName.isEmpty() || processName == "com.heytap.health"
        handleSleepModeEvents = processName.isEmpty() || processName == "com.heytap.health:transport"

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
                if (!handleEvents) return@intercept result
                try {
                    val context = chain.getArg(0) as? Context
                    val intent = chain.getArg(1) as? Intent
                    val action = intent?.action
                    if (action == ACTION_FALL_ASLEEP || action == ACTION_SLEEP_WAKEUP) {
                        log("WatchSleepState event: $action")
                    }
                    when (action) {
                        ACTION_FALL_ASLEEP -> if (context != null) {
                            val confirmedAt = readSleepState(context)?.takeIf { it > 0L }
                                ?: System.currentTimeMillis()
                            onFallAsleep(context, confirmedAt, "sleep_state_broadcast")
                        }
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

        if (handleEvents) {
            ensureConfigSafe(cl)
            startSleepStateWatcher(cl)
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
                    if (!handleSleepModeEvents) return@intercept chain.proceed()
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
            sleepModeSleeping = readSleepModeSleepingFile(app) ?: sp.getBoolean(KEY_SM_SLEEPING, false)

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
                            StatusBridge.notifyStatus(app)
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
            if (handleEvents) {
                targetClassLoader?.let { StatusBridge.install(app, it, ::log) }
            }
        }
    }

    private fun ensureConfigSafe(cl: ClassLoader) {
        if (configStarted) return
        try {
            val ctx = resolveContext(cl) ?: return
            ensureConfig(ctx)
        } catch (t: Throwable) {
            log("sleep state init failed: $t")
        }
    }

    private fun startSleepStateWatcher(cl: ClassLoader) {
        synchronized(lock) {
            if (stateWatcherStarted) return
            stateWatcherStarted = true
        }
        val thread = HandlerThread("OppoHealthSleepStateWatcher").apply { start() }
        val handler = Handler(thread.looper)
        var attempts = 0
        val task = object : Runnable {
            override fun run() {
                var done = false
                try {
                    val ctx = resolveContext(cl)
                    if (ctx != null) {
                        ensureConfigSafe(cl)
                        val state = readSleepState(ctx)
                        if (state != null) {
                            onPolledSleepState(ctx, state)
                            done = true
                        }
                    }
                } catch (_: Throwable) {
                }
                attempts++
                if (!done && attempts < 12) {
                    handler.postDelayed(this, STATE_POLL_INTERVAL_MS)
                } else if (!done) {
                    log("sleep state startup check skipped: state unavailable")
                }
            }
        }
        handler.post(task)
        log("sleep state startup check started")
    }

    fun currentSleepState(context: Context): Boolean? {
        val state = readSleepState(context) ?: return null
        return when {
            state > 0L -> true
            state == -1L -> false
            else -> null
        }
    }

    fun currentDisplaySleepState(context: Context): Boolean? {
        val scheme1Active = wakeEnabled || snoreEnabled
        val scheme2Active = sleepModeAlarm || snoreSleepMode
        val scheme2Sleeping = readSleepModeSleepingFile(context) ?: sleepModeSleeping
        return when {
            scheme1Active && scheme2Active -> {
                val s1 = currentSleepState(context)
                when {
                    s1 == true || scheme2Sleeping -> true
                    s1 == false || scheme2Sleeping -> false
                    else -> null
                }
            }
            scheme2Active -> scheme2Sleeping
            scheme1Active -> currentSleepState(context)
            else -> currentSleepState(context)
        }
    }

    private fun sleepModeStateFile(context: Context): java.io.File {
        val app = context.applicationContext ?: context
        return java.io.File(app.filesDir, "oppohealthtool_sleep_mode_state")
    }

    private fun readSleepModeSleepingFile(context: Context): Boolean? {
        try {
            val file = sleepModeStateFile(context)
            if (file.exists()) {
                val text = file.readText().trim()
                if (text == "1") return true
                if (text == "0") return false
            }
        } catch (_: Throwable) {
        }
        return null
    }

    private fun writeSleepModeSleeping(context: Context, sleeping: Boolean) {
        sleepModeSleeping = sleeping
        try {
            val file = sleepModeStateFile(context)
            val tmp = java.io.File(file.parentFile, file.name + ".tmp")
            tmp.writeText(if (sleeping) "1" else "0")
            if (!tmp.renameTo(file)) {
                file.writeText(if (sleeping) "1" else "0")
                tmp.delete()
            }
        } catch (_: Throwable) {
        }
    }

    private fun readSleepState(context: Context): Long? {
        val uri = Uri.parse(SLEEP_SETTINGS_URI)
        val resolver = context.contentResolver
        try {
            val bundle = resolver.call(uri, "GET_secure", KEY_SLEEP_BEGIN_SETTING, Bundle())
            parseSleepValue(bundle?.getString("value"))?.let { return it }
        } catch (_: Throwable) {
        }
        try {
            resolver.query(uri, arrayOf("name", "value"), null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                val valueIndex = cursor.getColumnIndex("value")
                if (nameIndex >= 0 && valueIndex >= 0) {
                    while (cursor.moveToNext()) {
                        if (cursor.getString(nameIndex) == KEY_SLEEP_BEGIN_SETTING) {
                            return parseSleepValue(cursor.getString(valueIndex))
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            if (!stateReadFailureLogged) {
                stateReadFailureLogged = true
                log("sleep state read failed: $t")
            }
        }
        return null
    }

    private fun parseSleepValue(value: String?): Long? =
        value?.trim()?.toLongOrNull()

    private fun onPolledSleepState(context: Context, state: Long) {
        val previous = synchronized(lock) {
            val old = lastObservedState
            lastObservedState = state
            old
        }
        if (previous == state) return
        if (state > 0L) {
            log("sleep state watcher: sleeping ${fmtDateTime(state)}")
            onFallAsleep(context, state, "sleep_state_poll")
        } else if (state == -1L) {
            val sp = prefs
            val hadSession = (previous != null && previous > 0L) ||
                sp?.getBoolean(KEY_HANDLED, false) == true ||
                sp?.getBoolean(KEY_SNORE_HANDLED, false) == true
            if (hadSession) {
                onWakeUp(context)
            } else {
                log("sleep state watcher: awake")
            }
        }
    }

    /** 定时唤醒 / 自动检测鼾声：OPPO 健康检测到入睡（广播或持久化睡眠状态） */
    private fun onFallAsleep(context: Context, confirmedAt: Long, source: String) {
        ensureConfig(context)
        val ctx = appContext ?: context
        val sp = prefs ?: return
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val lastEventAt = sp.getLong(KEY_LAST_SLEEP_AT, 0L)
            if (lastEventAt > 0L && kotlin.math.abs(confirmedAt - lastEventAt) < 15 * 60_000L) {
                log("fall asleep duplicate ignored [$source]")
                return
            }
            sp.edit().putLong(KEY_LAST_SLEEP_AT, confirmedAt).commit()
            log(
                "OPPO Health reported fall asleep [$source], confirmed=${fmtDateTime(confirmedAt)} " +
                    "(wakeEnabled=$wakeEnabled, sleepMode=$sleepModeAlarm, duration=${wakeMinutes}min, " +
                    "snoreEnabled=$snoreEnabled, snoreSleepMode=$snoreSleepMode)"
            )
            if (!wakeEnabled || sleepModeAlarm) {
                log("wake alarm skipped: wake feature disabled or sleep mode alarm active")
            } else {
                val lastTargetAt = sp.getLong(KEY_LAST_TARGET_AT, 0L)
                if (sp.getBoolean(KEY_HANDLED, false) && now < lastTargetAt) {
                    log("wake alarm skipped: same sleep session already handled, target=${fmtDateTime(lastTargetAt)}")
                } else {
                    val estSleepMs = confirmedAt - LEAD_MS
                    val durationMin = wakeMinutes.coerceIn(1, 24 * 60)
                    val targetMs = estSleepMs + durationMin * 60_000L
                    if (targetMs <= now) {
                        log("wake alarm skipped: target already passed ${fmtDateTime(targetMs)}")
                    } else {
                        createAndRecord(ctx, sp, targetMs, durationMin, KEY_HANDLED, KEY_LAST_TARGET_AT, KEY_LAST_SLEEP_AT, ALARM_LABEL, confirmedAt)
                    }
                }
            }
            if (snoreEnabled && !snoreSleepMode) {
                startSnoreSession(ctx, sp, now, KEY_SNORE_HANDLED, KEY_SNORE_START_AT, "sleep_state")
            } else {
                log("snore monitor skipped: sleep-state snore scheme disabled")
            }
            StatusBridge.notifyStatus(ctx)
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
                    .putBoolean(KEY_SM_SLEEPING, false)
                    .commit()
                writeSleepModeSleeping(ctx, false)
                log("OPPO Health sleep mode exited")
                StatusBridge.notifySleepStatus(ctx)
                return
            }
            sp.edit().putBoolean(KEY_SM_SLEEPING, true).commit()
            writeSleepModeSleeping(ctx, true)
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
            StatusBridge.notifySleepStatus(ctx)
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
            StatusBridge.notifyStatus(appContext ?: context)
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
