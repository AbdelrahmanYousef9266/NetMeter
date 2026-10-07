package com.teckflame.netmeter.core.data.source.usage

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Packages behind a UID, as far as NetMeter can see them. An interface so the repository can be tested. */
internal interface AppIdentityDataSource {
    /** The packages NetMeter can see for [uid], with labels; empty if it can see none. Blocking. */
    fun packagesForUid(uid: Int): List<RawPackage>
}

/**
 * [AppIdentityDataSource] over `PackageManager` (FR-TRAFFIC-009). On Android 11+ results are filtered by package
 * visibility: NetMeter sees only apps matched by its launcher `<queries>` intent (ADR-0013), so other apps come
 * back empty and are shown as "Other app (not visible to NetMeter)". Labels are read only to show them; nothing
 * is stored or logged.
 */
internal class AndroidAppIdentityDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : AppIdentityDataSource {
    override fun packagesForUid(uid: Int): List<RawPackage> {
        val packageManager = context.packageManager
        return packageManager.getPackagesForUid(uid).orEmpty().mapNotNull { packageName ->
            try {
                RawPackage(packageName, packageManager.applicationLabel(packageName))
            } catch (_: PackageManager.NameNotFoundException) {
                null // Uninstalled since the usage was recorded, or not visible.
            }
        }
    }

    private fun PackageManager.applicationLabel(packageName: String): String {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") // The flags overload exists from API 33.
            getApplicationInfo(packageName, 0)
        }
        return getApplicationLabel(info).toString()
    }
}
