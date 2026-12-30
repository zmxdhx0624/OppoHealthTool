package com.zmx.liquidxposed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.zmx.liquidxposed.ui.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppRoot()
        }
    }

    override fun onStart() {
        super.onStart()
        pushWristState()
    }

    override fun onStop() {
        super.onStop()
        pushWristState()
    }

    private fun pushWristState() {
        val enabled = AppPrefs.get(this).getBoolean(AppPrefs.KEY_WRIST_TEMP, true)
        ModuleState.broadcastWristTemp(this, enabled)
    }
}
