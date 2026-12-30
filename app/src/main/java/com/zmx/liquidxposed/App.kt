package com.zmx.liquidxposed

import android.app.Application
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                ModuleActivation.onServiceBound(service)
            }

            override fun onServiceDied(service: XposedService) {
                ModuleActivation.onServiceDied(service)
            }
        })
    }
}
