package com.teckflame.netmeter

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Hilt application root (ADR-0003). Registered in the manifest in build-order step 9. */
@HiltAndroidApp
class NetMeterApplication : Application()
