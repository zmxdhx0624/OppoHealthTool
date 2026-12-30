package com.zmx.liquidxposed.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

fun isNetworkAvailable(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Throwable) {
        false
    }
}

@Composable
fun RetryOnNetworkChange(
    active: Boolean,
    onRetry: () -> Unit
) {
    if (!active) return
    val context = LocalContext.current
    val latestOnRetry by rememberUpdatedState(onRetry)
    DisposableEffect(active, context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        var lastVpn: Boolean? = null
        var lastTriggerAt = 0L
        val registeredAt = SystemClock.elapsedRealtime()
        fun trigger() {
            if (!isNetworkAvailable(context)) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastTriggerAt > 800L) {
                lastTriggerAt = now
                latestOnRetry()
            }
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (SystemClock.elapsedRealtime() - registeredAt > 600L) {
                    trigger()
                }
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val vpn = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                if (lastVpn == null) {
                    lastVpn = vpn
                } else if (lastVpn != vpn) {
                    lastVpn = vpn
                    trigger()
                }
            }
        }
        if (cm != null) {
            try {
                cm.registerDefaultNetworkCallback(callback)
            } catch (_: Throwable) {
            }
        }
        onDispose {
            if (cm != null) {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (_: Throwable) {
                }
            }
        }
    }
}
