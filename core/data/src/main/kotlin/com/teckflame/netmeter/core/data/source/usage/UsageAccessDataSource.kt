package com.teckflame.netmeter.core.data.source.usage

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Usage Access state as Android reports it. An interface so the repository can be tested without Android. */
internal interface UsageAccessDataSource {
    /** The `AppOpsManager.MODE_*` value of `OPSTR_GET_USAGE_STATS` for NetMeter. */
    fun appOpMode(): Int

    /** Whether the `PACKAGE_USAGE_STATS` permission check passes (used when the mode is `MODE_DEFAULT`). */
    fun permissionGranted(): Boolean
}

/**
 * [UsageAccessDataSource] over `AppOpsManager` (FR-TRAFFIC-005, ADR-0013). `checkOpNoThrow(String, int, String)`
 * exists from API 19 and is the current API; `unsafeCheckOpNoThrow` was deprecated in API 36 in its favour.
 * Checked only when a screen asks; no app-op listener is registered (NFR-BATTERY-001).
 */
internal class AndroidUsageAccessDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : UsageAccessDataSource {
    override fun appOpMode(): Int = context.getSystemService(AppOpsManager::class.java)
        .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)

    override fun permissionGranted(): Boolean =
        context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
}
