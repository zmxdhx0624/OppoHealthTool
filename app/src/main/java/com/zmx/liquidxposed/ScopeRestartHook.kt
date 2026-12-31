package com.zmx.liquidxposed

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import io.github.libxposed.api.XposedModule

internal object ScopeRestartHook {
    private var registered = false
    private var logFn: (String) -> Unit = {}

    fun install(module: XposedModule, log: (String) -> Unit) {
        logFn = log
        try {
            val onCreate = Application::class.java.getDeclaredMethod("onCreate")
            module.hook(onCreate).intercept { chain ->
                val result = chain.proceed()
                val app = chain.thisObject as? Context
                if (app != null) register(app)
                result
            }
            log("scope restart hook ready")
        } catch (t: Throwable) {
            log("scope restart hook failed: $t")
        }
    }

    fun register(app: Context) {
        synchronized(this) {
            if (registered) return
            registered = true
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action != ScopeRestart.ACTION_RESTART_SCOPES) return
                log("restart scope requested: ${c?.packageName ?: app.packageName}")
                Handler(Looper.getMainLooper()).postDelayed({
                    Process.killProcess(Process.myPid())
                    Runtime.getRuntime().exit(0)
                }, 180)
            }
        }
        try {
            val filter = IntentFilter(ScopeRestart.ACTION_RESTART_SCOPES)
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                app.registerReceiver(receiver, filter)
            }
        } catch (t: Throwable) {
            log("scope restart receiver register failed: $t")
        }
    }

    private fun log(msg: String) {
        try { logFn(msg) } catch (_: Throwable) {}
    }
}
