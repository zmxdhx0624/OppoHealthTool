package com.zmx.liquidxposed

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import io.github.libxposed.service.XposedService

/**
 * 模块激活状态：由 libxposed service 通道决定。
 *
 * 只有模块在 LSPosed 管理器中「勾选启用」时，框架才会把 XposedService 绑定到模块 App 进程；
 * 未勾选/未启用时不会收到 service，从而主页可以正确显示「未激活」。
 */
object ModuleActivation {
    private val _activated = MutableStateFlow(false)
    val activated: StateFlow<Boolean> = _activated.asStateFlow()

    private val _frameworkInfo = MutableStateFlow<String?>(null)
    val frameworkInfo: StateFlow<String?> = _frameworkInfo.asStateFlow()

    fun onServiceBound(service: XposedService) {
        _activated.value = true
        _frameworkInfo.value = runCatching {
            "${service.frameworkName} ${service.frameworkVersion}"
        }.getOrNull()
    }

    fun onServiceDied(service: XposedService) {
        _activated.value = false
        _frameworkInfo.value = null
    }
}
