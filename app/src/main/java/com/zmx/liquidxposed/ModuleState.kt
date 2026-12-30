package com.zmx.liquidxposed

import android.content.Context
import android.content.Intent

/**
 * 模块 App 与目标进程（OPPO 健康）之间的功能开关实时同步通道。
 *
 * LSPosed 的 remote preferences 在目标进程内是启动时的只读快照，且目标进程常驻时不会刷新；
 * 因此模块内切换开关后，额外通过显式广播（含 sticky，便于新注册的接收器立刻拿到最新状态）
 * 通知目标进程中的 Hook 实时启用/还原功能。
 */
object ModuleState {
    const val ACTION_STATE_CHANGED = "com.zmx.liquidxposed.action.STATE_CHANGED"
    const val EXTRA_WRIST_TEMP = "wrist_temp"
    const val TARGET_PACKAGE = "com.heytap.health"

    fun broadcastWristTemp(context: Context, enabled: Boolean) {
        val intent = Intent(ACTION_STATE_CHANGED)
            .setPackage(TARGET_PACKAGE)
            .putExtra(EXTRA_WRIST_TEMP, enabled)
        try {
            context.sendStickyBroadcast(intent)
        } catch (_: Throwable) {
        }
        try {
            context.sendBroadcast(intent)
        } catch (_: Throwable) {
        }
    }
}
