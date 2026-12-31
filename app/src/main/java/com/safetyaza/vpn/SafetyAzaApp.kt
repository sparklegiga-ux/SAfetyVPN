package com.safetyaza.vpn

import android.app.Application
import android.util.Log
import libv2ray.Libv2ray

class SafetyAzaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching {
            Libv2ray.initCoreEnv(filesDir.absolutePath, "")
        }.onFailure { error ->
            Log.e(TAG, "Failed to initialize Xray core env", error)
        }
    }

    companion object {
        private const val TAG = "SafetyAzaApp"
    }
}
