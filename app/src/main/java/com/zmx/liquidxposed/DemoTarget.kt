package com.zmx.liquidxposed

/**
 * 模块自带的示例目标类，供 onPackageReady 里做无副作用的 API 102 hook 演示。
 * 它只存在于本模块 APK 中，不会影响被注入应用自身的逻辑。
 */
class DemoTarget {
    fun ping(): String = "ping"
}
