package com.teckflame.netmeter

import android.app.Application
import android.os.StrictMode
import dagger.hilt.android.HiltAndroidApp

/** Hilt application root (ADR-0003). */
@HiltAndroidApp
class NetMeterApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            enableStrictMode()
        }
    }

    /** Debug builds only: log main-thread I/O and leaked resources (SEC-CTRL-015, TC-V01-031). */
    private fun enableStrictMode() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build(),
        )
    }
}
