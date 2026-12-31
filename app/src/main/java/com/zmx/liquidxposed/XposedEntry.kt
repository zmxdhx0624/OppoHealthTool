package com.zmx.liquidxposed

import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

/**
 * LSPosed（libxposed）API 102 模块入口。
 * 入口类名需与 META-INF/xposed/java_init.list 中保持一致。
 */
class XposedEntry : XposedModule() {

    companion object {
        const val TAG = "OppoHealthTool"
        const val PKG_OPPO_HEALTH = "com.heytap.health"
        const val PKG_CLOCK = "com.coloros.alarmclock"
    }

    private var processName: String = ""

    private fun remotePrefs() = getRemotePreferences("liquidxposed")

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        processName = param.processName
        log(Log.INFO, TAG, "onModuleLoaded: process=${param.processName}")
        log(Log.INFO, TAG, "framework=$frameworkName($frameworkVersionCode) api=$apiVersion")
    }

    override fun onPackageLoaded(param: PackageLoadedParam) {
        val prefs = remotePrefs()
        val verbose = prefs.getBoolean("feature_verbose_log", prefs.getBoolean("verbose_log", false))
        if (verbose) {
            log(Log.INFO, TAG, "onPackageLoaded: ${param.packageName}")
        }
    }

    override fun onPackageReady(param: PackageReadyParam) {
        log(Log.INFO, TAG, "onPackageReady: ${param.packageName}, first=${param.isFirstPackage}")
        if (!param.isFirstPackage) return

        val prefs = remotePrefs()
        if (param.packageName == PKG_OPPO_HEALTH || param.packageName == PKG_CLOCK) {
            ScopeRestartHook.install(this) { msg -> log(Log.INFO, TAG, msg) }
        }

        // 功能一：OPPO 健康「手腕温度显示」
        // 始终安装 Hook，开关状态在运行期实时读取 remote prefs，这样切换开关无需重启进程即可生效/还原
        if (param.packageName == PKG_OPPO_HEALTH) {
            try {
                WristTemperatureHook.install(
                    module = this,
                    cl = param.classLoader,
                    isEnabled = { getRemotePreferences("liquidxposed").getBoolean("feature_wrist_temp", true) }
                ) { msg ->
                    log(Log.INFO, TAG, msg)
                }
            } catch (t: Throwable) {
                log(Log.ERROR, TAG, "wrist temperature hook setup failed", t)
            }
            // 功能二：定时唤醒 / 定时睡眠闹钟（Hook OPPO 健康自身的睡眠状态与睡眠模式事件，触发后通过时钟 Hook 创建闹钟）
            try {
                SleepWakeHook.install(
                    module = this,
                    cl = param.classLoader,
                    isEnabled = {
                        val p = getRemotePreferences("liquidxposed")
                        p.getBoolean("feature_wake_enabled", true) && p.getInt("feature_wake_scheme", 0) == 0
                    },
                    isSleepModeEnabled = {
                        val p = getRemotePreferences("liquidxposed")
                        p.getBoolean("feature_wake_enabled", true) && p.getInt("feature_wake_scheme", 0) == 1
                    },
                    getMinutes = { getRemotePreferences("liquidxposed").getInt("feature_wake_minutes", 450) },
                    isSnoreEnabled = {
                        val p = getRemotePreferences("liquidxposed")
                        p.getBoolean("feature_snore_enabled", false) && p.getInt("feature_snore_scheme", 0) == 0
                    },
                    isSnoreSleepModeEnabled = {
                        val p = getRemotePreferences("liquidxposed")
                        p.getBoolean("feature_snore_enabled", false) && p.getInt("feature_snore_scheme", 0) == 1
                    },
                    processName = processName
                ) { msg ->
                    log(Log.INFO, TAG, msg)
                }
            } catch (t: Throwable) {
                log(Log.ERROR, TAG, "sleep wake hook setup failed", t)
            }
            return
        }

        // 功能三：ColorOS 时钟（接收 ContentResolver.call 创建并调度闹钟）
        if (param.packageName == PKG_CLOCK) {
            try {
                ClockAlarmHook.install(this, param.classLoader) { msg ->
                    log(Log.INFO, TAG, msg)
                }
            } catch (t: Throwable) {
                log(Log.ERROR, TAG, "clock alarm hook setup failed", t)
            }
            return
        }

        // 示例 Hook（仅对模块自身进程做无副作用演示）
        if (param.packageName != "com.oppohealth.tool") return
        val demoHookEnabled = prefs.getBoolean("feature_demo_hook", prefs.getBoolean("demo_hook", false))
        if (!demoHookEnabled) {
            log(Log.INFO, TAG, "demo hook disabled, skip")
            return
        }

        try {
            val targetClass = Class.forName("com.zmx.liquidxposed.DemoTarget", true, param.classLoader)
            val targetMethod = targetClass.getDeclaredMethod("ping")

            hook(targetMethod).intercept { chain ->
                val original = chain.proceed() as String
                original + " · hooked(api $apiVersion)"
            }

            // 触发一次示例调用，验证 hook 已生效
            val instance = targetClass.getDeclaredConstructor().newInstance()
            val result = getInvoker(targetMethod).invoke(instance)
            log(Log.INFO, TAG, "demo hook result: $result")
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "demo hook setup failed", t)
        }
    }
}