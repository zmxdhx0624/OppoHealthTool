package com.zmx.liquidxposed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log

internal object StatusBridge {
    private fun log(msg: String) {
        try { logFn(msg) } catch (_: Throwable) {}
    }

    private const val TAG = "OppoHealthTool"
    private const val MODULE_PACKAGE = "com.oppohealth.tool"
    private const val DATA_READ_OPTION = "com.heytap.databaseengine.option.DataReadOption"
    private const val SPORT_API = "com.heytap.databaseengine.api.SportHealthDataAPI"
    private const val SPORT_API_INTERFACE = "com.heytap.databaseengine.api.ISportHealthDataAPI"
    private const val RX_OBSERVABLE = "io.reactivex.rxjava3.core.Observable"
    private const val STAT_STORE =
        "com.heytap.databaseengineservice.store.business.wristtemperature.WristTemperatureStatStore"

    private var registered = false
    private var classLoader: ClassLoader? = null
    private var logFn: (String) -> Unit = {}
    private var wristQueryFailureLogged = false

    @Volatile private var wrist: Int = 0
    @Volatile private var base: Int = 0
    @Volatile private var date: Int = 0
    @Volatile private var wristRefreshedAt: Long = 0L

    fun install(context: Context, cl: ClassLoader, log: (String) -> Unit) {
        classLoader = cl
        logFn = log
        synchronized(this) {
            if (registered) return
            registered = true
        }
        val app = context.applicationContext ?: context
        ScopeRestartHook.register(app)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action != ModuleState.ACTION_STATUS_REQUEST) return
                val ctx = c?.applicationContext ?: app
                val pending = goAsync()
                Thread({
                    try {
                        refreshWristIfNeeded(ctx, force = true)
                    } catch (t: Throwable) {
                        Log.w(TAG, "status bridge wrist query failed", t)
                        log("status bridge wrist query failed: $t")
                    } finally {
                        try {
                            sendStatus(ctx)
                        } finally {
                            pending.finish()
                        }
                    }
                }, "OppoHealthStatusQuery").start()
            }
        }
        try {
            val filter = IntentFilter(ModuleState.ACTION_STATUS_REQUEST)
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                app.registerReceiver(receiver, filter)
            }
            log("status bridge ready")
        } catch (t: Throwable) {
            log("status bridge register failed: $t")
        }
    }

    fun updateFromStats(stats: List<*>?, context: Context?) {
        val entry = latestEntry(stats) ?: return
        wrist = entry.second
        base = entry.third
        date = entry.first
        wristRefreshedAt = System.currentTimeMillis()
        if (context != null) sendStatus(context)
    }

    fun notifyStatus(context: Context) {
        sendStatus(context, includeWrist = true)
    }

    fun notifySleepStatus(context: Context) {
        sendStatus(context, includeWrist = false)
    }

    private fun sendStatus(context: Context, includeWrist: Boolean = true) {
        val sleep = SleepWakeHook.currentDisplaySleepState(context)
        val intent = Intent(ModuleState.ACTION_STATUS_CHANGED)
            .setPackage(MODULE_PACKAGE)
            .putExtra(ModuleState.EXTRA_SLEEP_KNOWN, sleep != null)
            .putExtra(ModuleState.EXTRA_SLEEPING, sleep == true)
            .putExtra(ModuleState.EXTRA_UPDATED_AT, System.currentTimeMillis())
        if (includeWrist) {
            intent.putExtra(ModuleState.EXTRA_WRIST_CURRENT, wrist)
            intent.putExtra(ModuleState.EXTRA_WRIST_BASE, base)
            intent.putExtra(ModuleState.EXTRA_WRIST_DATE, date)
        }
        try {
            context.sendBroadcast(intent)
        } catch (_: Throwable) {
        }
    }

    private fun refreshWristIfNeeded(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        val minInterval = if (force) 2200L else 60_000L
        if (wrist > 0 && now - wristRefreshedAt < minInterval) return
        val cl = classLoader ?: return
        val result = queryLatestWrist(cl)
        if (result != null) {
            wrist = result.second
            base = result.third
            date = result.first
            wristRefreshedAt = now
            wristQueryFailureLogged = false
            log("wrist temperature queried: ${result.second / 100f}℃ date=${result.first}")
        }
    }

    private fun readSsoid(cl: ClassLoader): String {
        try {
            val account = Class.forName("qg.a", false, cl).getMethod("h").invoke(null)
            val ssoid = account?.javaClass?.getMethod("getSsoid")?.invoke(account) as? String
            if (!ssoid.isNullOrBlank()) return ssoid
        } catch (t: Throwable) {
            log("ssoid read failed: $t")
        }
        return ""
    }

    private fun buildOption(cl: ClassLoader, ssoid: String): Any {
        val optClass = Class.forName(DATA_READ_OPTION, false, cl)
        val option = optClass.getDeclaredConstructor().newInstance()
        val now = System.currentTimeMillis()
        optClass.getMethod("setSsoid", String::class.java).invoke(option, ssoid)
        optClass.getMethod("setStartTime", Long::class.javaPrimitiveType).invoke(option, now - 7 * 24 * 3600_000L)
        optClass.getMethod("setEndTime", Long::class.javaPrimitiveType).invoke(option, now)
        optClass.getMethod("setGroupUnitType", Int::class.javaPrimitiveType).invoke(option, 4)
        optClass.getMethod("setDataTable", Int::class.javaPrimitiveType).invoke(option, 1064)
        optClass.getMethod("setSortOrder", Int::class.javaPrimitiveType).invoke(option, 0)
        return option
    }

    private fun queryLatestWrist(cl: ClassLoader): Triple<Int, Int, Int>? {
        val ssoid = readSsoid(cl)
        if (ssoid.isBlank()) {
            if (!wristQueryFailureLogged) {
                wristQueryFailureLogged = true
                log("wrist temperature query skipped: empty ssoid")
            }
            return null
        }
        val option = try {
            buildOption(cl, ssoid)
        } catch (t: Throwable) {
            log("wrist option build failed: $t")
            return null
        }
        val optClass = option.javaClass
        try {
            val apiClass = Class.forName(SPORT_API, false, cl)
            val api = apiClass.getMethod("getInstance").invoke(null)
            val apiInterface = Class.forName(SPORT_API_INTERFACE, false, cl)
            val observable = apiInterface.getMethod("readSportHealthData", optClass).invoke(api, option)
            if (observable != null) {
                val rxClass = Class.forName(RX_OBSERVABLE, false, cl)
                val emitted = rxClass.getMethod("blockingFirst").invoke(observable)
                val list = when (emitted) {
                    is List<*> -> emitted
                    null -> null
                    else -> try {
                        emitted.javaClass.getMethod("getObj").invoke(emitted) as? List<*>
                    } catch (_: Throwable) {
                        null
                    }
                }
                val best = latestEntry(list)
                if (best != null) {
                    log("wrist temperature api ok: ${best.second / 100f}℃")
                    return best
                }
                log("wrist temperature api empty: result=${emitted?.javaClass?.name}, size=${list?.size ?: 0}")
            }
        } catch (t: Throwable) {
            log("wrist temperature api query failed: $t")
        }
        try {
            val storeClass = Class.forName(STAT_STORE, false, cl)
            val store = storeClass.getDeclaredConstructor().newInstance()
            val list = storeClass.getMethod("h", optClass).invoke(store, option) as? List<*>
            val best = latestEntry(list)
            if (best != null) {
                log("wrist temperature store ok: ${best.second / 100f}℃")
                return best
            }
            log("wrist temperature store empty: size=${list?.size ?: 0}, ssoidLen=${ssoid.length}")
        } catch (t: Throwable) {
            if (!wristQueryFailureLogged) {
                wristQueryFailureLogged = true
                log("wrist temperature store failed: $t")
            }
        }
        return null
    }

    private fun latestEntry(stats: List<*>?): Triple<Int, Int, Int>? {
        if (stats.isNullOrEmpty()) return null
        var best: Triple<Int, Int, Int>? = null
        for (item in stats) {
            if (item == null) continue
            val date = callInt(item, "getDate") ?: continue
            val wrist = callInt(item, "getWristTemperature") ?: continue
            val base = callInt(item, "getDayBaseLineWristTemperature") ?: continue
            if (wrist !in 1..10000 || base !in 1..10000) continue
            if (date !in 19000101..29991231) continue
            if (best == null || date > best.first) {
                best = Triple(date, wrist, base)
            }
        }
        return best
    }

    private fun callInt(obj: Any, method: String): Int? = try {
        obj.javaClass.getMethod(method).invoke(obj) as? Int
    } catch (_: Throwable) {
        null
    }
}
