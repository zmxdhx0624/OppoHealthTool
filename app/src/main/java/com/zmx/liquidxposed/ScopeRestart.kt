package com.zmx.liquidxposed

import android.content.Context
import android.content.Intent

object ScopeRestart {
    const val ACTION_RESTART_SCOPES = "com.oppohealth.tool.action.RESTART_SCOPES"
    val SCOPE_PACKAGES = listOf("com.heytap.health", "com.coloros.alarmclock")

    fun restartAll(context: Context) {
        for (pkg in SCOPE_PACKAGES) {
            try {
                context.sendBroadcast(Intent(ACTION_RESTART_SCOPES).setPackage(pkg))
            } catch (_: Throwable) {
            }
        }
    }
}
