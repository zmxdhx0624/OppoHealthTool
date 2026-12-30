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
    }

    private fun remotePrefs() = getRemotePreferences("liquidxposed")

    override fun onModuleLoaded(param: ModuleLoadedParam) {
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
            return
        }

        // 功能二：示例 Hook（仅对模块自身进程做无副作用演示）
        if (param.packageName != "com.zmx.liquidxposed") return
        val demoHookEnabled = prefs.getBoolean("feature_demo_hook", prefs.getBoolean("demo_hook", true))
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